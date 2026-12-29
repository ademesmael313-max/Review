import {randomBytes} from 'node:crypto';
import type {AccountDeps} from './accountDeps';
import type {GoogleTokens} from './googleClient';

export const STATE_TTL_MS = 10 * 60 * 1000;

export function createState(): string {
  return randomBytes(24).toString('base64url');
}

export function buildAuthorizationUrl(
  config: AccountDeps['config'],
  state: string,
): string {
  const url = new URL('https://accounts.google.com/o/oauth2/v2/auth');
  url.searchParams.set('client_id', config.clientId);
  url.searchParams.set('redirect_uri', config.redirectUri);
  url.searchParams.set('response_type', 'code');
  url.searchParams.set('scope', config.scopes.join(' '));
  url.searchParams.set('state', state);
  url.searchParams.set('access_type', 'offline');
  url.searchParams.set('prompt', 'consent');
  url.searchParams.set('include_granted_scopes', 'true');
  return url.toString();
}

export interface TokenExchangeResult extends GoogleTokens {
  idToken: string | null;
}

export async function exchangeAuthorizationCode(
  config: AccountDeps['config'],
  code: string,
  fetchImpl: typeof fetch = fetch,
): Promise<TokenExchangeResult> {
  const body = new URLSearchParams({
    code,
    client_id: config.clientId,
    client_secret: config.clientSecret,
    redirect_uri: config.redirectUri,
    grant_type: 'authorization_code',
  });
  const response = await fetchImpl(config.tokenUrl, {
    method: 'POST',
    headers: {'content-type': 'application/x-www-form-urlencoded'},
    body: body.toString(),
    signal: AbortSignal.timeout(15_000),
  });
  if (!response.ok) {
    const text = await response.text().catch(() => '');
    throw new Error(`Google rejected the authorization code (${response.status}): ${text.slice(0, 200)}`);
  }
  const payload = (await response.json()) as {
    access_token?: string;
    refresh_token?: string;
    expires_in?: number;
    scope?: string;
    token_type?: string;
    id_token?: string;
  };
  if (!payload.access_token) {
    throw new Error('Google token response did not include an access token.');
  }
  return {
    accessToken: payload.access_token,
    refreshToken: payload.refresh_token ?? null,
    expiresAt: Date.now() + (payload.expires_in ?? 3600) * 1000,
    scope: payload.scope ?? config.scopes.join(' '),
    tokenType: payload.token_type ?? 'Bearer',
    idToken: payload.id_token ?? null,
  };
}

export async function createOauthState(deps: AccountDeps, uid: string): Promise<{state: string; url: string}> {
  const state = createState();
  await deps.store.saveOauthState({
    state,
    uid,
    expiresAt: Date.now() + STATE_TTL_MS,
    used: false,
  });
  return {state, url: buildAuthorizationUrl(deps.config, state)};
}

export interface CallbackResult {
  uid: string;
  email: string | null;
}

/**
 * Exchanges the authorization code, stores the refresh token encrypted, and creates the
 * account document. The `state` value is single use and short lived.
 */
export async function handleOauthCallback(
  deps: AccountDeps,
  input: {code?: unknown; state?: unknown},
): Promise<CallbackResult> {
  if (typeof input?.code !== 'string' || !input.code) {
    throw new Error('Missing authorization code.');
  }
  if (typeof input?.state !== 'string' || !input.state) {
    throw new Error('Missing OAuth state.');
  }

  const pending = await deps.store.consumeOauthState(input.state);
  if (!pending) {
    throw new Error('This authorization link has expired. Start the connection again.');
  }

  const tokens = await exchangeAuthorizationCode(deps.config, input.code);
  const {saveConnection} = await import('./connections');
  await saveConnection(deps, pending.uid, tokens);

  const now = Date.now();
  const existing = await deps.store.getAccount(pending.uid);
  await deps.store.upsertAccount({
    uid: pending.uid,
    email: existing?.email ?? null,
    displayName: existing?.displayName ?? null,
    createdAt: existing?.createdAt ?? now,
    updatedAt: now,
    selectedLocationIds: existing?.selectedLocationIds ?? [],
  });

  return {uid: pending.uid, email: existing?.email ?? null};
}
