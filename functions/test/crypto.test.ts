import {createTokenCipher, CryptoError, decryptSecret, encryptSecret, parseEncryptionKey} from '../src/crypto';

const KEY = Buffer.alloc(32, 9).toString('base64');

describe('token encryption', () => {
  it('round-trips a refresh token', () => {
    const cipher = createTokenCipher(KEY);
    const encrypted = cipher.encrypt('1//refresh-token-value');
    expect(encrypted).not.toContain('refresh-token-value');
    expect(encrypted.startsWith('v1.')).toBe(true);
    expect(cipher.decrypt(encrypted)).toBe('1//refresh-token-value');
  });

  it('produces a different ciphertext for the same plaintext', () => {
    const key = parseEncryptionKey(KEY);
    expect(encryptSecret('same', key)).not.toBe(encryptSecret('same', key));
  });

  it('rejects tampered payloads', () => {
    const key = parseEncryptionKey(KEY);
    const payload = encryptSecret('secret', key);
    const parts = payload.split('.');
    const tampered = `${parts[0]}.${parts[1]}.${parts[2]}.${Buffer.from('other').toString('base64')}`;
    expect(() => decryptSecret(tampered, key)).toThrow(CryptoError);
  });

  it('rejects unsupported formats and wrong key sizes', () => {
    expect(() => decryptSecret('nonsense', parseEncryptionKey(KEY))).toThrow(CryptoError);
    expect(() => parseEncryptionKey('short')).toThrow(CryptoError);
    expect(() => createTokenCipher(undefined)).toThrow(CryptoError);
  });
});
