import {createCipheriv, createDecipheriv, randomBytes} from 'node:crypto';

/**
 * AES-256-GCM envelope encryption for OAuth refresh tokens.
 *
 * The payload format is `v1.<base64 iv>.<base64 tag>.<base64 ciphertext>` so the key can be
 * rotated later by changing the version prefix. Tokens never touch Firestore in plaintext.
 */

const VERSION = 'v1';
const ALGORITHM = 'aes-256-gcm';
const IV_BYTES = 12;
const KEY_BYTES = 32;

export class CryptoError extends Error {
  constructor(message: string) {
    super(message);
    this.name = 'CryptoError';
  }
}

export function parseEncryptionKey(key: string | undefined | null): Buffer {
  if (!key) {
    throw new CryptoError('TOKEN_ENCRYPTION_KEY is not configured.');
  }
  const buffer = Buffer.from(key, 'base64');
  if (buffer.length !== KEY_BYTES) {
    throw new CryptoError('TOKEN_ENCRYPTION_KEY must be a base64-encoded 32-byte key.');
  }
  return buffer;
}

export function encryptSecret(plaintext: string, key: Buffer): string {
  const iv = randomBytes(IV_BYTES);
  const cipher = createCipheriv(ALGORITHM, key, iv);
  const ciphertext = Buffer.concat([cipher.update(plaintext, 'utf8'), cipher.final()]);
  const tag = cipher.getAuthTag();
  return [VERSION, iv.toString('base64'), tag.toString('base64'), ciphertext.toString('base64')].join('.');
}

export function decryptSecret(payload: string, key: Buffer): string {
  const parts = payload.split('.');
  if (parts.length !== 4 || parts[0] !== VERSION) {
    throw new CryptoError('Unsupported encrypted token format.');
  }
  const [, ivPart, tagPart, dataPart] = parts;
  try {
    const decipher = createDecipheriv(ALGORITHM, key, Buffer.from(ivPart, 'base64'));
    decipher.setAuthTag(Buffer.from(tagPart, 'base64'));
    const plaintext = Buffer.concat([
      decipher.update(Buffer.from(dataPart, 'base64')),
      decipher.final(),
    ]);
    return plaintext.toString('utf8');
  } catch (error) {
    throw new CryptoError('Encrypted token could not be decrypted.');
  }
}

export function createTokenCipher(key: string | undefined | null) {
  const encryptionKey = parseEncryptionKey(key);
  return {
    encrypt: (plaintext: string) => encryptSecret(plaintext, encryptionKey),
    decrypt: (payload: string) => decryptSecret(payload, encryptionKey),
  };
}

export type TokenCipher = ReturnType<typeof createTokenCipher>;
