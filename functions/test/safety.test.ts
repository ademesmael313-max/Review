import {
  detectSeriousAllegation,
  normalizeLanguage,
  sanitizeDrafts,
} from '../src/safety';

describe('safety', () => {
  it('detects serious allegations', () => {
    expect(detectSeriousAllegation('I got food poisoning and went to hospital.').serious).toBe(true);
    expect(detectSeriousAllegation('The staff were racist to my family.').serious).toBe(true);
    expect(detectSeriousAllegation('I burned my hand on the hot plate.').serious).toBe(true);
    expect(detectSeriousAllegation('The latte was a bit cold.').serious).toBe(false);
  });

  it('normalizes language aliases and tags', () => {
    expect(normalizeLanguage('Spanish')).toBe('es');
    expect(normalizeLanguage('pt-BR')).toBe('pt-BR');
    expect(normalizeLanguage('')).toBe('en');
    expect(normalizeLanguage('not a language')).toBe('en');
  });

  it('strips refund and discount promises', () => {
    const result = sanitizeDrafts(
      ['We will give you a full refund.', 'Thanks for the feedback.', 'We will add a discount next time.'],
      {serious: false, ownerAllowsCompensation: false},
    );
    expect(result.join(' ')).not.toMatch(/refund|discount/i);
  });

  it('allows compensation when the owner explicitly asks', () => {
    const result = sanitizeDrafts(
      ['We would like to offer a refund.', 'Thanks for the feedback.', 'We appreciate your patience.'],
      {serious: false, ownerAllowsCompensation: true},
    );
    expect(result[0]).toMatch(/refund/i);
  });

  it('guarantees a private-contact draft for serious allegations', () => {
    const result = sanitizeDrafts(
      ['Thanks for the feedback.', 'We are sorry you feel this way.', 'Please come back soon.'],
      {serious: true, ownerAllowsCompensation: false},
    );
    expect(result[0]).toMatch(/privately|contact our team/i);
    expect(result).toHaveLength(3);
  });
});
