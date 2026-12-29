import {HttpsError} from 'firebase-functions/v2/https';
import type {AccountDeps} from './accountDeps';
import type {ConnectionRecord} from './accountTypes';

const EXPIRY_SKEW_MS = 60_000;

export function notConnected(): HttpsError {
  return new HttpsError(
    'failed-precondition',
    'Google Business Profile is not connected. Connect it from Accounts first.',
  );
}

/**
 * Returns a usable access token, refreshing and re-encrypting the token pair when the
 * cached access token is close to expiry. Refresh tokens are stored encrypted only.
 */
export async function getValidAccessToken(deps: AccountDeps, uid: string): Promise<string> {
  const connection = await deps.store.getConnection(uid);
  if (!connection) throw notConnected();

  const now = Date.now();
  if (connection.expiresAt - now > EXPIRY_SKEW_MS) {
    return deps.cipher.decrypt(connection.accessTokenEnc);
  }

  const refreshToken = deps.cipher.decrypt(connection.refreshTokenEnc);
  const client = deps.createClient('');
  let tokens;
  try {
    tokens = await client.refreshAccessToken(refreshToken);
  } catch (error) {
    throw new HttpsError(
      'unauthenticated',
      `Google rejected the saved credentials. Reconnect the account. ${(error as Error).message}`,
    );
  }

  const updated: ConnectionRecord = {
    accessTokenEnc: deps.cipher.encrypt(tokens.accessToken),
    refreshTokenEnc: tokens.refreshToken ? deps.cipher.encrypt(tokens.refreshToken) : connection.refreshTokenEnc,
    expiresAt: tokens.expiresAt,
    scopes: tokens.scope ? tokens.scope.split(/\s+/).filter(Boolean) : connection.scopes,
    connectedAt: connection.connectedAt,
  };
  await deps.store.saveConnection(uid, updated);
  return tokens.accessToken;
}

export async function saveConnection(
  deps: AccountDeps,
  uid: string,
  tokens: {accessToken: string; refreshToken: string | null; expiresAt: number; scope: string},
): Promise<void> {
  if (!tokens.refreshToken) {
    throw new HttpsError(
      'failed-precondition',
      'Google did not return a refresh token. Remove app access in your Google account and connect again.',
    );
  }
  await deps.store.saveConnection(uid, {
    accessTokenEnc: deps.cipher.encrypt(tokens.accessToken),
    refreshTokenEnc: deps.cipher.encrypt(tokens.refreshToken),
    expiresAt: tokens.expiresAt,
    scopes: tokens.scope ? tokens.scope.split(/\s+/).filter(Boolean) : [],
    connectedAt: Date.now(),
  });
}

export async function disconnectConnection(deps: AccountDeps, uid: string): Promise<void> {
  const connection = await deps.store.getConnection(uid);
  if (connection) {
    try {
      const refreshToken = deps.cipher.decrypt(connection.refreshTokenEnc);
      await deps.createClient('').revokeToken(refreshToken);
    } catch {
      // Revoking is best effort; the local token is deleted either way.
    }
  }
  await deps.store.deleteConnection(uid);
}
