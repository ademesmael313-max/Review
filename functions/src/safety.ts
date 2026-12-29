export interface SeriousAllegationResult {
  serious: boolean;
  matches: string[];
}

const SERIOUS_PATTERNS: Array<{ label: string; pattern: RegExp }> = [
  { label: 'injury', pattern: /\b(injur|hurt|wound|burn|scalded?|cut myself|broke my|fracture)\w*/i },
  { label: 'food poisoning', pattern: /\b(food poison\w*|poisoned|salmonella|e\.?\s?coli|listeria|vomited|hospitali[sz]ed)\b/i },
  { label: 'discrimination', pattern: /\b(discriminat\w*|racist|racism|sexist|homophob\w*|transphob\w*|bigot\w*)\b/i },
  { label: 'assault', pattern: /\b(assault\w*|attacked|hit me|slapped|threatened me|harass\w*)\b/i },
  { label: 'legal threat', pattern: /\b(lawsuit|sue you|legal action|lawyer|attorney|court)\b/i },
];

const UNSAFE_PATTERNS: Array<{ label: string; pattern: RegExp }> = [
  { label: 'refund', pattern: /\b(refund\w*|money back|reimburse\w*)\b/i },
  { label: 'discount', pattern: /\b(discount\w*|coupon\w*|voucher\w*|gift card\w*|free (?:meal|item|drink|order))\b/i },
  { label: 'compensation', pattern: /\b(compensat\w*|goodwill gesture|on the house)\b/i },
  { label: 'fault', pattern: /\b(our fault|we are liable|we admit|we accept liability|negligence|guilty)\b/i },
];

const PRIVATE_CONTACT_PATTERN =
  /\b(privat\w*|contact us|reach out|call us|email us|message us|dm us|speak with our team|talk to our manager)\b/i;

const LANGUAGE_ALIASES: Record<string, string> = {
  english: 'en',
  spanish: 'es',
  french: 'fr',
  german: 'de',
  portuguese: 'pt',
  italian: 'it',
  arabic: 'ar',
  amharic: 'am',
  chinese: 'zh',
  japanese: 'ja',
  korean: 'ko',
  hindi: 'hi',
  russian: 'ru',
  turkish: 'tr',
  dutch: 'nl',
};

export function detectSeriousAllegation(text: string): SeriousAllegationResult {
  const matches: string[] = [];
  for (const { label, pattern } of SERIOUS_PATTERNS) {
    if (pattern.test(text)) matches.push(label);
  }
  return { serious: matches.length > 0, matches };
}

export function normalizeLanguage(value: string | null | undefined): string {
  const raw = (value ?? '').trim();
  if (!raw) return 'en';
  const alias = LANGUAGE_ALIASES[raw.toLowerCase()];
  if (alias) return alias;
  if (/^[a-z]{2,3}(-[A-Za-z0-9]{2,8})*$/i.test(raw)) return raw;
  return 'en';
}

export function ownerRequestsCompensation(ownerNotes: string | undefined): boolean {
  if (!ownerNotes) return false;
  return /\b(refund|discount|compensat|coupon|voucher|gift card)\b/i.test(ownerNotes);
}

function containsPrivateContact(draft: string): boolean {
  return PRIVATE_CONTACT_PATTERN.test(draft);
}

export function privateContactFallback(): string {
  return 'Thank you for telling us. We take this seriously and would like to look into it properly. Please contact our team privately so we can help.';
}

export function neutralFallback(): string {
  return 'Thank you for your feedback. We appreciate you taking the time to share it and will use it to improve.';
}

export function seriousWarning(): string {
  return 'This review may describe a serious incident. Do not speculate or admit fault. Reply briefly and move the conversation to a private channel.';
}

/**
 * Removes unsafe commitments from model drafts and guarantees a short private-contact
 * reply when the review contains a serious allegation.
 */
export function sanitizeDrafts(
  drafts: string[],
  options: {
    serious: boolean;
    ownerAllowsCompensation: boolean;
  },
): string[] {
  const cleaned = drafts
    .map((draft) => draft.trim())
    .filter((draft) => draft.length > 0)
    .map((draft) => {
      const unsafe = UNSAFE_PATTERNS.some(({ pattern }) => pattern.test(draft));
      if (unsafe && !options.ownerAllowsCompensation) {
        return options.serious ? privateContactFallback() : neutralFallback();
      }
      return draft;
    });

  const result = [...cleaned];
  if (options.serious && !result.some(containsPrivateContact)) {
    result.unshift(privateContactFallback());
  }
  while (result.length < 3) {
    result.push(options.serious ? privateContactFallback() : neutralFallback());
  }
  return result.slice(0, 3);
}
