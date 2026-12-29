import {detectSeriousAllegation, ownerRequestsCompensation} from './safety';

export type ModerationDecision = 'approved' | 'rejected';

export interface ModerationResult {
  decision: ModerationDecision;
  reason: string | null;
}

const REFUND_PATTERN = /\b(refund\w*|money back|reimburse\w*)\b/i;
const DISCOUNT_PATTERN = /\b(discount\w*|coupon\w*|voucher\w*|gift card\w*|free (?:meal|item|drink|order))\b/i;
const FAULT_PATTERN = /\b(our fault|we are liable|we admit|we accept liability|negligence|guilty)\b/i;
const CONTACT_PATTERN = /\b(privat\w*|contact us|reach out|call us|email us|message us|dm us|speak with our team|talk to our manager)\b/i;
const URL_PATTERN = /https?:\/\//i;
const EMAIL_PATTERN = /[\w.+-]+@[\w-]+\.[\w.]+/;
const PHONE_PATTERN = /\+?\d[\d\s().-]{7,}\d/;

export const MAX_REPLY_LENGTH = 4096;
export const MIN_REPLY_LENGTH = 2;

/**
 * Server-side gate applied to every reply before it is sent to Google.
 * The owner may explicitly authorise compensation in their notes; everything else that
 * admits fault, offers money, leaks personal details, or skips the private channel on a
 * serious allegation is rejected with a human-readable reason.
 */
export function moderateReply(
  comment: string,
  context: {
    reviewComment?: string;
    allowCompensation?: boolean;
    allowPrivateDetails?: boolean;
  } = {},
): ModerationResult {
  const text = comment.trim();
  if (text.length < MIN_REPLY_LENGTH) {
    return {decision: 'rejected', reason: 'The reply is too short to post.'};
  }
  if (text.length > MAX_REPLY_LENGTH) {
    return {decision: 'rejected', reason: `The reply is too long (max ${MAX_REPLY_LENGTH} characters).`};
  }

  const allowCompensation = context.allowCompensation ?? false;
  if (!allowCompensation && REFUND_PATTERN.test(text)) {
    return {decision: 'rejected', reason: 'Refunds and money-back offers must be handled privately. Remove the offer or ask your manager to approve compensation.'};
  }
  if (!allowCompensation && DISCOUNT_PATTERN.test(text)) {
    return {decision: 'rejected', reason: 'Discounts, coupons, and free items must be handled privately. Remove the offer from the public reply.'};
  }
  if (FAULT_PATTERN.test(text)) {
    return {decision: 'rejected', reason: 'Do not admit fault or liability in a public reply. Describe what you will do next instead.'};
  }

  if (!context.allowPrivateDetails) {
    if (EMAIL_PATTERN.test(text)) {
      return {decision: 'rejected', reason: 'Do not publish an email address in a public reply.'};
    }
    if (PHONE_PATTERN.test(text)) {
      return {decision: 'rejected', reason: 'Do not publish a phone number in a public reply.'};
    }
    if (URL_PATTERN.test(text)) {
      return {decision: 'rejected', reason: 'Links are not allowed in public replies.'};
    }
  }

  const serious = detectSeriousAllegation(context.reviewComment ?? '');
  if (serious.serious && !CONTACT_PATTERN.test(text)) {
    return {
      decision: 'rejected',
      reason: `This review describes ${serious.matches.join(', ')}. Keep the public reply brief and invite the customer to contact you privately.`,
    };
  }

  return {decision: 'approved', reason: null};
}

export function compensationAllowed(notes: string | undefined): boolean {
  return ownerRequestsCompensation(notes);
}
