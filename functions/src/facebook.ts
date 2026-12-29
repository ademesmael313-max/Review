import {HttpsError} from 'firebase-functions/v2/https';
import type {AccountStore, ReviewRecord} from './accountTypes';
import type {TokenCipher} from './crypto';
import type {FacebookClient, FacebookConfig} from './facebookClient';
import {
  FACEBOOK_READ_CAPABILITY,
  FACEBOOK_READ_REASON,
  FACEBOOK_REPLY_CAPABILITY,
  FACEBOOK_REPLY_REASON,
  FACEBOOK_SCOPES,
  type FacebookPageRecord,
  type FacebookSyncResult,
  type ManualAction,
} from './facebookTypes';
import {STATE_TTL_MS, createState} from './oauth';

export interface FacebookDeps {
  store: AccountStore;
  cipher: TokenCipher;
  config: FacebookConfig;
  createClient: () => FacebookClient;
  now?: () => number;
}

export interface FacebookContext {
  auth?: {uid: string} | null;
  app?: {appId: string} | null;
}

export const MAX_PAGES_PER_PAGE = 5;

function now(deps: FacebookDeps): number {
  return deps.now ? deps.now() : Date.now();
}

function requireAccount(ctx: FacebookContext): string {
  if (!ctx.auth?.uid) throw new HttpsError('unauthenticated', 'Sign in to continue.');
  if (!ctx.app?.appId) throw new HttpsError('permission-denied', 'App Check verification is required.');
  return ctx.auth.uid;
}

export function isTokenExpired(expiresAt: number, at: number = Date.now()): boolean {
  return expiresAt > 0 && expiresAt - at < 60_000;
}

export function buildFacebookAuthUrl(config: FacebookConfig, state: string): string {
  const url = new URL(`https://www.facebook.com/${config.apiVersion}/dialog/oauth`);
  url.searchParams.set('client_id', config.appId);
  url.searchParams.set('redirect_uri', config.redirectUri);
  url.searchParams.set('state', state);
  url.searchParams.set('scope', FACEBOOK_SCOPES.join(','));
  url.searchParams.set('response_type', 'code');
  url.searchParams.set('auth_type', 'rerequest');
  return url.toString();
}

export async function createFacebookAuthState(deps: FacebookDeps, uid: string): Promise<{state: string; url: string}> {
  const state = createState();
  await deps.store.saveOauthState({state, uid, expiresAt: now(deps) + STATE_TTL_MS, used: false});
  return {state, url: buildFacebookAuthUrl(deps.config, state)};
}

export async function handleFacebookCallback(
  deps: FacebookDeps,
  input: {code?: unknown; state?: unknown},
): Promise<{uid: string}> {
  if (typeof input?.code !== 'string' || !input.code) throw new Error('Missing authorization code.');
  if (typeof input?.state !== 'string' || !input.state) throw new Error('Missing OAuth state.');

  const pending = await deps.store.consumeOauthState(input.state);
  if (!pending) throw new Error('This authorization link has expired. Start the connection again.');

  const client = deps.createClient();
  const shortLived = await client.exchangeCode(input.code);
  const longLived = await client.extendUserToken(shortLived.accessToken);
  const debug = await client.debugToken(longLived.accessToken);
  if (!debug.isValid) throw new Error('Facebook rejected the access token.');

  const missing = FACEBOOK_SCOPES.filter((scope) => debug.scopes.length > 0 && !debug.scopes.includes(scope));
  if (missing.length > 0) {
    throw new Error(`Facebook did not grant: ${missing.join(', ')}. Grant the requested permissions and try again.`);
  }

  await deps.store.saveFacebookConnection(pending.uid, {
    userTokenEnc: deps.cipher.encrypt(longLived.accessToken),
    expiresAt: debug.expiresAt || longLived.expiresAt,
    appScopedUserId: debug.userId,
    scopes: debug.scopes.length > 0 ? debug.scopes : [...FACEBOOK_SCOPES],
    connectedAt: now(deps),
  });

  const account = await deps.store.getAccount(pending.uid);
  await deps.store.upsertAccount({
    uid: pending.uid,
    email: account?.email ?? null,
    displayName: account?.displayName ?? null,
    createdAt: account?.createdAt ?? now(deps),
    updatedAt: now(deps),
    selectedLocationIds: account?.selectedLocationIds ?? [],
  });

  return {uid: pending.uid};
}

async function readUserToken(deps: FacebookDeps, uid: string): Promise<{token: string; connection: Awaited<ReturnType<AccountStore['getFacebookConnection']>>}> {
  const connection = await deps.store.getFacebookConnection(uid);
  if (!connection) {
    throw new HttpsError('failed-precondition', 'Facebook is not connected. Connect a Page from Accounts first.');
  }
  if (isTokenExpired(connection.expiresAt, now(deps))) {
    throw new HttpsError(
      'unauthenticated',
      'The Facebook connection expired. Reconnect Facebook to continue.',
    );
  }
  return {token: deps.cipher.decrypt(connection.userTokenEnc), connection};
}

export async function listFacebookPages(
  deps: FacebookDeps,
  ctx: FacebookContext,
): Promise<{pages: FacebookPageRecord[]; needsReconnect: boolean}> {
  const uid = requireAccount(ctx);
  const connection = await deps.store.getFacebookConnection(uid);
  if (!connection) {
    throw new HttpsError('failed-precondition', 'Facebook is not connected. Connect a Page from Accounts first.');
  }
  // An expired token still returns the stored Pages so the reconnect banner can render.
  if (isTokenExpired(connection.expiresAt, now(deps))) {
    return {pages: await deps.store.listFacebookPages(uid), needsReconnect: true};
  }
  const token = deps.cipher.decrypt(connection.userTokenEnc);
  const client = deps.createClient();
  const pages = await client.listPages(token);

  const existing = await deps.store.listFacebookPages(uid);
  const selected = new Set(existing.filter((page) => page.selected).map((page) => page.id));
  const saved: FacebookPageRecord[] = [];
  for (const page of pages) {
    if (!page.accessToken) continue;
    const record: FacebookPageRecord = {
      id: page.id,
      name: page.name,
      category: page.category,
      selected: selected.has(page.id),
      pageTokenEnc: deps.cipher.encrypt(page.accessToken),
      connectedAt: now(deps),
    };
    await deps.store.saveFacebookPage(uid, record);
    saved.push(record);
  }
  return {pages: saved, needsReconnect: false};
}

export async function setSelectedFacebookPages(
  deps: FacebookDeps,
  ctx: FacebookContext,
  pageIds: string[],
): Promise<{pages: FacebookPageRecord[]}> {
  const uid = requireAccount(ctx);
  const unique = [...new Set(pageIds.map((id) => String(id).trim()).filter(Boolean))];
  const known = await deps.store.listFacebookPages(uid);
  const knownIds = new Set(known.map((page) => page.id));
  const unknown = unique.filter((id) => !knownIds.has(id));
  if (unknown.length > 0) throw new HttpsError('invalid-argument', `Unknown Page: ${unknown[0]}`);
  await deps.store.setSelectedFacebookPages(uid, unique);
  return {pages: known.map((page) => ({...page, selected: unique.includes(page.id)}))};
}

function toFacebookReview(
  pageId: string,
  pageName: string,
  recommendation: {id: string; reviewerName: string | null; rating: number | null; recommendationType: 'positive' | 'negative' | null; reviewText: string | null; createdTime: number | null},
  existing: ReviewRecord | null,
): ReviewRecord {
  return {
    id: `fb_${recommendation.id}`,
    platform: 'facebook',
    locationId: pageId,
    locationName: pageName,
    googleReviewName: '',
    reviewerName: recommendation.reviewerName,
    // Facebook recommendations are not star ratings.
    rating: null,
    comment: recommendation.reviewText ?? '',
    recommendation: recommendation.recommendationType,
    replyStatus: existing?.replyStatus ?? 'pending',
    replyComment: existing?.replyComment ?? null,
    rejectionReason: existing?.rejectionReason ?? null,
    errorMessage: existing?.errorMessage ?? null,
    sourceCreatedAt: recommendation.createdTime ?? 0,
    updatedAt: Date.now(),
    manualCopiedAt: existing?.manualCopiedAt ?? null,
    manualOpenedAt: existing?.manualOpenedAt ?? null,
  };
}

/**
 * Syncs recommendations for the selected Pages. Each Page is isolated: a failure on one
 * Page is collected in `failures` and never stops the others (or the Google source).
 */
export async function syncFacebookRecommendations(
  deps: FacebookDeps,
  ctx: FacebookContext,
  options: {maxPages?: number} = {},
): Promise<FacebookSyncResult> {
  const uid = requireAccount(ctx);

  if (!deps.config.readEnabled) {
    return {
      status: 'unavailable',
      synced: 0,
      pages: 0,
      reason: FACEBOOK_READ_REASON,
      failures: [],
    };
  }

  const connection = await deps.store.getFacebookConnection(uid);
  if (!connection) {
    return {status: 'not-connected', synced: 0, pages: 0, reason: 'Facebook is not connected.', failures: []};
  }
  if (isTokenExpired(connection.expiresAt, now(deps))) {
    return {
      status: 'not-connected',
      synced: 0,
      pages: 0,
      reason: 'The Facebook connection expired. Reconnect Facebook to continue.',
      failures: [],
    };
  }

  const pages = (await deps.store.listFacebookPages(uid)).filter((page) => page.selected);
  const client = deps.createClient();
  const maxPages = options.maxPages ?? MAX_PAGES_PER_PAGE;

  let synced = 0;
  const failures: Array<{pageId: string; reason: string}> = [];

  for (const page of pages) {
    let cursor: string | null = null;
    let pageCount = 0;
    try {
      const pageToken = deps.cipher.decrypt(page.pageTokenEnc);
      do {
        const result = await client.listRecommendations(pageToken, page.id, cursor ?? undefined);
        for (const recommendation of result.items) {
          const id = `fb_${recommendation.id}`;
          const existing = await deps.store.getReview(uid, id);
          await deps.store.saveReview(uid, toFacebookReview(page.id, page.name, recommendation, existing));
          synced += 1;
        }
        cursor = result.next;
        pageCount += 1;
      } while (cursor && pageCount < maxPages);
    } catch (error) {
      failures.push({pageId: page.id, reason: (error as Error).message});
    }
  }

  return {status: 'synced', synced, pages: pages.length, reason: null, failures};
}

/** Scheduler entry point: no callable auth context, the uid is already trusted. */
export async function syncFacebookForUid(deps: FacebookDeps, uid: string): Promise<FacebookSyncResult> {
  return syncFacebookRecommendations(deps, {auth: {uid}, app: {appId: 'scheduler'}});
}

export interface FacebookStatus {
  connected: boolean;
  needsReconnect: boolean;
  expiresAt: number;
  pages: FacebookPageRecord[];
  readCapability: typeof FACEBOOK_READ_CAPABILITY;
  readReason: string;
  replyCapability: typeof FACEBOOK_REPLY_CAPABILITY;
  replyReason: string;
  scopes: string[];
}

export async function getFacebookStatus(deps: FacebookDeps, ctx: FacebookContext): Promise<FacebookStatus> {
  const uid = requireAccount(ctx);
  const connection = await deps.store.getFacebookConnection(uid);
  const pages = await deps.store.listFacebookPages(uid);
  const at = now(deps);
  return {
    connected: connection !== null,
    needsReconnect: connection !== null && isTokenExpired(connection.expiresAt, at),
    expiresAt: connection?.expiresAt ?? 0,
    pages,
    readCapability: FACEBOOK_READ_CAPABILITY,
    readReason: FACEBOOK_READ_REASON,
    replyCapability: FACEBOOK_REPLY_CAPABILITY,
    replyReason: FACEBOOK_REPLY_REASON,
    scopes: connection?.scopes ?? [...FACEBOOK_SCOPES],
  };
}

export async function disconnectFacebook(deps: FacebookDeps, ctx: FacebookContext): Promise<{connected: boolean}> {
  const uid = requireAccount(ctx);
  const connection = await deps.store.getFacebookConnection(uid);
  if (connection) {
    try {
      const client = deps.createClient();
      await client.revokePermissions(
        deps.cipher.decrypt(connection.userTokenEnc),
        connection.appScopedUserId ?? 'me',
      );
    } catch {
      // Revoking is best effort; the stored token is deleted regardless.
    }
  }
  await deps.store.deleteFacebookConnection(uid);
  return {connected: false};
}

/**
 * Records that the owner copied or opened a recommendation in Facebook. This is an audit
 * trail for the manual fallback — it never marks a reply as posted.
 */
export async function recordManualAction(
  deps: FacebookDeps,
  ctx: FacebookContext,
  input: {reviewId: string; action: ManualAction},
): Promise<{reviewId: string; action: ManualAction; at: number}> {
  const uid = requireAccount(ctx);
  const reviewId = typeof input?.reviewId === 'string' ? input.reviewId : '';
  const action = input?.action;
  if (!reviewId) throw new HttpsError('invalid-argument', 'reviewId is required.');
  if (action !== 'copied' && action !== 'opened') {
    throw new HttpsError('invalid-argument', 'action must be copied or opened.');
  }
  const review = await deps.store.getReview(uid, reviewId);
  if (!review) throw new HttpsError('not-found', 'That recommendation is not in this account.');

  const at = now(deps);
  await deps.store.saveReview(uid, {
    ...review,
    manualCopiedAt: action === 'copied' ? at : review.manualCopiedAt ?? null,
    manualOpenedAt: action === 'opened' ? at : review.manualOpenedAt ?? null,
    updatedAt: at,
  });
  return {reviewId, action, at};
}

export function facebookDepsFromConfig(
  store: AccountStore,
  cipher: TokenCipher,
  config: FacebookConfig,
  createClient: () => FacebookClient,
): FacebookDeps {
  return {store, cipher, config, createClient};
}
