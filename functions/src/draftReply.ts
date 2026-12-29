import {HttpsError} from 'firebase-functions/v2/https';
import {AiTimeoutError} from './aiClient';
import {buildSystemPrompt, buildUserPrompt} from './prompt';
import {
  detectSeriousAllegation,
  normalizeLanguage,
  ownerRequestsCompensation,
  sanitizeDrafts,
  seriousWarning,
} from './safety';
import {TONES, type CallableContext, type DraftReplyDeps, type DraftReplyInput, type DraftReplyOutput, type Tone} from './types';

const MAX_REVIEW_CHARS = 4000;
const MAX_NOTES_CHARS = 2000;
const MAX_BUSINESS_CHARS = 200;
const DEFAULT_TIMEOUT_MS = 20_000;

export class ValidationError extends Error {}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null && !Array.isArray(value);
}

function requireString(value: unknown, field: string, max: number, allowEmpty = false): string {
  if (typeof value !== 'string') {
    throw new ValidationError(`${field} must be a string.`);
  }
  const trimmed = value.trim();
  if (!allowEmpty && trimmed.length === 0) {
    throw new ValidationError(`${field} is required.`);
  }
  if (trimmed.length > max) {
    throw new ValidationError(`${field} is too long (max ${max} characters).`);
  }
  return trimmed;
}

export function validateInput(data: unknown): DraftReplyInput {
  if (!isRecord(data)) throw new ValidationError('Request body must be an object.');

  const reviewText = requireString(data.reviewText, 'reviewText', MAX_REVIEW_CHARS);
  const businessName = requireString(data.businessName, 'businessName', MAX_BUSINESS_CHARS);
  const tone = data.tone;
  if (typeof tone !== 'string' || !TONES.includes(tone as Tone)) {
    throw new ValidationError('tone must be one of Warm, Professional, or Short.');
  }

  let rating: number | null = null;
  if (data.rating !== null && data.rating !== undefined) {
    if (typeof data.rating !== 'number' || !Number.isInteger(data.rating) || data.rating < 1 || data.rating > 5) {
      throw new ValidationError('rating must be an integer from 1 to 5, or null.');
    }
    rating = data.rating;
  }

  const ownerNotes = data.ownerNotes === undefined || data.ownerNotes === null
    ? undefined
    : requireString(data.ownerNotes, 'ownerNotes', MAX_NOTES_CHARS, true);
  const languageHint = data.languageHint === undefined || data.languageHint === null
    ? undefined
    : requireString(data.languageHint, 'languageHint', 32, true);

  return {reviewText, rating, businessName, tone: tone as Tone, ownerNotes, languageHint};
}

interface ParsedModelOutput {
  language: string;
  seriousAllegation: boolean;
  warning: string | null;
  drafts: string[];
}

export function parseModelOutput(text: string): ParsedModelOutput {
  const cleaned = text
    .trim()
    .replace(/^```(?:json)?/i, '')
    .replace(/```$/, '')
    .trim();
  const start = cleaned.indexOf('{');
  const end = cleaned.lastIndexOf('}');
  const json = start >= 0 && end > start ? cleaned.slice(start, end + 1) : cleaned;

  let parsed: unknown;
  try {
    parsed = JSON.parse(json);
  } catch {
    throw new Error('AI provider returned invalid JSON.');
  }
  if (!isRecord(parsed)) throw new Error('AI provider returned an unexpected shape.');

  const rawDrafts = Array.isArray(parsed.drafts) ? parsed.drafts : [];
  const drafts = rawDrafts
    .filter((draft): draft is string => typeof draft === 'string')
    .map((draft) => draft.trim())
    .filter((draft) => draft.length > 0);

  return {
    language: normalizeLanguage(typeof parsed.language === 'string' ? parsed.language : null),
    seriousAllegation: parsed.seriousAllegation === true,
    warning: typeof parsed.warning === 'string' && parsed.warning.trim().length > 0 ? parsed.warning.trim() : null,
    drafts,
  };
}

export async function handleDraftReply(
  data: unknown,
  context: CallableContext,
  deps: DraftReplyDeps,
): Promise<DraftReplyOutput> {
  if (!context.auth?.uid) {
    throw new HttpsError('unauthenticated', 'Sign in to generate reply drafts.');
  }
  if (!context.app?.appId) {
    throw new HttpsError('permission-denied', 'App Check verification is required.');
  }

  let input: DraftReplyInput;
  try {
    input = validateInput(data);
  } catch (error) {
    if (error instanceof ValidationError) {
      throw new HttpsError('invalid-argument', error.message);
    }
    throw error;
  }

  await deps.rateLimiter.consume(context.auth.uid);

  const detected = detectSeriousAllegation(`${input.reviewText}\n${input.ownerNotes ?? ''}`);
  const timeoutMs = Number(process.env.AI_TIMEOUT_MS ?? DEFAULT_TIMEOUT_MS);
  const system = buildSystemPrompt();
  const user = buildUserPrompt(input);

  let response;
  try {
    response = await deps.ai.generate({
      system,
      user,
      model: deps.model,
      timeoutMs,
    });
  } catch (error) {
    if (error instanceof AiTimeoutError) {
      throw new HttpsError('deadline-exceeded', 'Draft generation timed out. Please try again.');
    }
    throw new HttpsError('internal', 'Drafts could not be generated. Please try again.');
  }

  let parsed: ParsedModelOutput;
  try {
    parsed = parseModelOutput(response.text);
  } catch {
    throw new HttpsError('internal', 'Drafts could not be generated. Please try again.');
  }

  const serious = detected.serious || parsed.seriousAllegation;
  const sanitized = sanitizeDrafts(parsed.drafts, {
    serious,
    ownerAllowsCompensation: ownerRequestsCompensation(input.ownerNotes),
  });

  return {
    drafts: sanitized,
    language: parsed.language,
    warning: serious ? (parsed.warning ?? seriousWarning()) : null,
    seriousAllegation: serious,
    model: response.model || deps.model,
  };
}
