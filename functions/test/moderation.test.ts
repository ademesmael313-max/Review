import {moderateReply} from '../src/moderation';

const review = 'The sandwich was fine.';

describe('reply moderation', () => {
  it('approves a normal reply', () => {
    const result = moderateReply('Thanks for the kind words — we hope to see you again.', {reviewComment: review});
    expect(result.decision).toBe('approved');
    expect(result.reason).toBeNull();
  });

  it('rejects refund offers with a reason', () => {
    const result = moderateReply('We will refund your order today.', {reviewComment: review});
    expect(result.decision).toBe('rejected');
    expect(result.reason).toMatch(/refund/i);
  });

  it('rejects discounts and free items', () => {
    expect(moderateReply('Here is a free meal on us.', {reviewComment: review}).decision).toBe('rejected');
    expect(moderateReply('Take 20% discount next time.', {reviewComment: review}).decision).toBe('rejected');
  });

  it('rejects admissions of fault', () => {
    const result = moderateReply('It was our fault, we accept liability.', {reviewComment: review});
    expect(result.decision).toBe('rejected');
    expect(result.reason).toMatch(/fault|liability/i);
  });

  it('rejects personal contact details', () => {
    expect(moderateReply('Email us at owner@example.com', {reviewComment: review}).decision).toBe('rejected');
    expect(moderateReply('Call +1 555 123 4567', {reviewComment: review}).decision).toBe('rejected');
    expect(moderateReply('See https://example.com/menu', {reviewComment: review}).decision).toBe('rejected');
  });

  it('requires a private channel for serious allegations', () => {
    const serious = 'I got food poisoning after eating here.';
    const rejected = moderateReply('Sorry about that, we hope you feel better.', {reviewComment: serious});
    expect(rejected.decision).toBe('rejected');
    expect(rejected.reason).toMatch(/food poisoning/i);

    const approved = moderateReply(
      'We are sorry to hear this. Please contact our team privately so we can look into it.',
      {reviewComment: serious},
    );
    expect(approved.decision).toBe('approved');
  });

  it('allows compensation only when the owner asked for it', () => {
    const allowed = moderateReply('We would like to refund your visit.', {
      reviewComment: review,
      allowCompensation: true,
    });
    expect(allowed.decision).toBe('approved');
  });

  it('rejects replies that are too short or too long', () => {
    expect(moderateReply('x', {reviewComment: review}).decision).toBe('rejected');
    expect(moderateReply('a'.repeat(5000), {reviewComment: review}).decision).toBe('rejected');
  });
});
