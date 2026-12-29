export const TONES = ['Warm', 'Professional', 'Short'] as const;

export type Tone = (typeof TONES)[number];

export interface DraftReplyInput {
  reviewText: string;
  rating: number | null;
  businessName: string;
  tone: Tone;
  ownerNotes?: string;
  languageHint?: string;
}

export interface DraftReplyOutput {
  drafts: string[];
  language: string;
  warning: string | null;
  seriousAllegation: boolean;
  model: string;
}

export interface AiGenerateRequest {
  system: string;
  user: string;
  model: string;
  timeoutMs: number;
}

export interface AiGenerateResponse {
  text: string;
  model: string;
}

export interface AiClient {
  generate(request: AiGenerateRequest): Promise<AiGenerateResponse>;
}

export interface RateLimiter {
  consume(uid: string): Promise<void>;
}

export interface CallableContext {
  auth?: { uid: string } | null;
  app?: { appId: string } | null;
}

export interface DraftReplyDeps {
  ai: AiClient;
  rateLimiter: RateLimiter;
  model: string;
  now?: () => number;
}
