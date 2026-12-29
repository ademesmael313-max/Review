import {createTokenCipher} from '../src/crypto';
import {createFacebookClient, facebookConfigFromEnv} from '../src/facebookClient';
import {createGoogleBusinessClient} from '../src/googleClient';
import {createOauthState} from '../src/oauth';
import {
  createFacebookAuthState,
  disconnectFacebook,
  getFacebookStatus,
  handleFacebookCallback,
  listFacebookPages,
  recordManualAction,
  setSelectedFacebookPages,
  syncFacebookRecommendations,
} from '../src/facebook';
import {syncReviews as syncGoogleReviews} from '../src/syncReviews';
import {listGoogleLocationsForAccount, setSelectedLocations} from '../src/accountHandlers';
import type {FacebookDeps} from '../src/facebook';
import type {AccountDeps} from '../src/accountDeps';
import {InMemoryAccountStore, createMockFacebookServer, createMockGoogleServer, type MockFacebookServer, type MockGoogleServer} from './fakes';

const KEY = Buffer.alloc(32, 5).toString('base64');
const UID = 'user-1';
const CTX = {auth: {uid: UID}, app: {appId: 'app-1'}};

function facebookDeps(
  store: InMemoryAccountStore,
  server: MockFacebookServer,
  overrides: Partial<ReturnType<typeof facebookConfigFromEnv>> = {},
): FacebookDeps {
  const config = {
    appId: 'app-id',
    appSecret: 'app-secret',
    redirectUri: 'https://example.com/facebook',
    apiBaseUrl: server.baseUrl,
    apiVersion: 'v26.0',
    readEnabled: true,
    ...overrides,
  };
  return {
    store,
    cipher: createTokenCipher(KEY),
    config,
    createClient: () =>
      createFacebookClient({
        baseUrl: config.apiBaseUrl,
        appId: config.appId,
        appSecret: config.appSecret,
        redirectUri: config.redirectUri,
        apiVersion: config.apiVersion,
      }),
  };
}

async function connectFacebook(store: InMemoryAccountStore, deps: FacebookDeps) {
  const {state} = await createFacebookAuthState(deps, UID);
  await handleFacebookCallback(deps, {code: 'fb-code', state});
}

describe('Facebook Pages against a mock Graph server', () => {
  let store: InMemoryAccountStore;
  let server: MockFacebookServer;
  let deps: FacebookDeps;

  beforeEach(async () => {
    store = new InMemoryAccountStore();
    server = await createMockFacebookServer();
    deps = facebookDeps(store, server);
    await store.upsertAccount({
      uid: UID,
      email: 'owner@example.com',
      displayName: 'Owner',
      createdAt: Date.now(),
      updatedAt: Date.now(),
      selectedLocationIds: [],
    });
  });

  afterEach(async () => {
    await server.close();
  });

  it('requests only the permissions Phase 0 confirmed', () => {
    const {state, url} = buildAuthUrl();
    const parsed = new URL(url);
    expect(parsed.searchParams.get('scope')).toBe('pages_show_list,pages_read_user_content');
    expect(parsed.searchParams.get('state')).toBe(state);
    expect(parsed.searchParams.get('auth_type')).toBe('rerequest');

    function buildAuthUrl() {
      const {buildFacebookAuthUrl} = require('../src/facebook');
      return {state: 'abc', url: buildFacebookAuthUrl(deps.config, 'abc')};
    }
  });

  it('stores the long-lived user token encrypted and rejects reused state', async () => {
    const {state} = await createFacebookAuthState(deps, UID);
    await handleFacebookCallback(deps, {code: 'fb-code', state});

    const connection = store.facebookConnections.get(UID);
    expect(connection?.userTokenEnc).not.toContain('fb-long-lived-token');
    expect(deps.cipher.decrypt(connection!.userTokenEnc)).toBe('fb-long-lived-token');
    await expect(handleFacebookCallback(deps, {code: 'fb-code', state})).rejects.toThrow(/expired/i);
  });

  it('rejects a login that did not grant the requested permissions', async () => {
    server.state.scopes = ['email'];
    const {state} = await createFacebookAuthState(deps, UID);
    await expect(handleFacebookCallback(deps, {code: 'fb-code', state})).rejects.toThrow(/did not grant/i);
  });

  it('lists Pages with encrypted page tokens and keeps the selection', async () => {
    await connectFacebook(store, deps);
    const {pages} = await listFacebookPages(deps, CTX);
    expect(pages.map((page) => page.id)).toEqual(['page-1', 'page-2']);
    expect(pages[0].pageTokenEnc).not.toContain('page-token-1');
    expect(deps.cipher.decrypt(pages[0].pageTokenEnc)).toBe('page-token-1');

    const selected = await setSelectedFacebookPages(deps, CTX, ['page-2']);
    expect(selected.pages.find((page) => page.id === 'page-2')?.selected).toBe(true);
  });

  it('stays unavailable when Graph reading is not enabled', async () => {
    await connectFacebook(store, deps);
    await listFacebookPages(deps, CTX);
    await setSelectedFacebookPages(deps, CTX, ['page-1']);

    const disabled = facebookDeps(store, server, {readEnabled: false});
    const result = await syncFacebookRecommendations(disabled, CTX);
    expect(result.status).toBe('unavailable');
    expect(result.reason).toMatch(/error 12|deprecated/i);
    expect(server.state.ratingCalls).toHaveLength(0);
  });

  it('syncs recommendations page by page into the same review model', async () => {
    await connectFacebook(store, deps);
    await listFacebookPages(deps, CTX);
    await setSelectedFacebookPages(deps, CTX, ['page-1', 'page-2']);

    const result = await syncFacebookRecommendations(deps, CTX);
    expect(result.status).toBe('synced');
    expect(result.synced).toBe(3);
    expect(result.failures).toEqual([]);
    expect(server.state.ratingCalls).toEqual(['page-1', 'page-1', 'page-2', 'page-2']);

    const reviews = await store.listReviews(UID);
    const facebook = reviews.filter((review) => review.platform === 'facebook');
    expect(facebook).toHaveLength(3);
    expect(facebook.every((review) => review.rating === null)).toBe(true);
    const negative = facebook.find((review) => review.recommendation === 'negative');
    expect(negative?.comment).toBe('Rude staff');
    expect(negative?.locationName).toBe('Café Downtown');
  });

  it('keeps syncing other Pages when one fails', async () => {
    await connectFacebook(store, deps);
    await listFacebookPages(deps, CTX);
    await setSelectedFacebookPages(deps, CTX, ['page-1', 'page-2']);
    server.state.failRatingsFor = ['page-1'];

    const result = await syncFacebookRecommendations(deps, CTX);
    expect(result.status).toBe('synced');
    expect(result.failures).toHaveLength(1);
    expect(result.failures[0].pageId).toBe('page-1');
    expect(result.failures[0].reason).toMatch(/code 12/);
    // The healthy Page still synced.
    const reviews = await store.listReviews(UID);
    expect(reviews.some((review) => review.id === 'fb_rec-3')).toBe(true);
  });

  it('reports an expired token as needing a reconnect', async () => {
    await connectFacebook(store, deps);
    await listFacebookPages(deps, CTX);
    await setSelectedFacebookPages(deps, CTX, ['page-1']);

    // Simulate the long-lived token expiring between syncs.
    const connection = store.facebookConnections.get(UID)!;
    store.facebookConnections.set(UID, {...connection, expiresAt: Date.now() - 10_000});

    const status = await getFacebookStatus(deps, CTX);
    expect(status.connected).toBe(true);
    expect(status.needsReconnect).toBe(true);
    expect(status.readCapability).toBe('unavailable');
    expect(status.replyCapability).toBe('unavailable');

    // Stored Pages stay visible so the reconnect banner has context.
    const pages = await listFacebookPages(deps, CTX);
    expect(pages.needsReconnect).toBe(true);
    expect(pages.pages).toHaveLength(2);

    const result = await syncFacebookRecommendations(deps, CTX);
    expect(result.status).toBe('not-connected');
    expect(result.reason).toMatch(/expired/i);
  });

  it('records copy/open actions without claiming a reply was posted', async () => {
    await connectFacebook(store, deps);
    await listFacebookPages(deps, CTX);
    await setSelectedFacebookPages(deps, CTX, ['page-1']);
    await syncFacebookRecommendations(deps, CTX);

    await recordManualAction(deps, CTX, {reviewId: 'fb_rec-1', action: 'copied'});
    await recordManualAction(deps, CTX, {reviewId: 'fb_rec-1', action: 'opened'});

    const review = await store.getReview(UID, 'fb_rec-1');
    expect(review?.manualCopiedAt).toBeGreaterThan(0);
    expect(review?.manualOpenedAt).toBeGreaterThan(0);
    expect(review?.replyStatus).toBe('pending');
    expect(review?.replyComment).toBeNull();
  });

  it('disconnects and clears the stored token', async () => {
    await connectFacebook(store, deps);
    await disconnectFacebook(deps, CTX);
    const status = await getFacebookStatus(deps, CTX);
    expect(status.connected).toBe(false);
  });

  it('does not block Google sync when every Facebook Page fails', async () => {
    await connectFacebook(store, deps);
    await listFacebookPages(deps, CTX);
    await setSelectedFacebookPages(deps, CTX, ['page-1', 'page-2']);
    server.state.failRatingsFor = ['page-1', 'page-2'];

    const facebookResult = await syncFacebookRecommendations(deps, CTX);
    expect(facebookResult.failures).toHaveLength(2);
    expect(facebookResult.synced).toBe(0);

    const googleServer = await createMockGoogleServer();
    try {
      const googleDeps: AccountDeps = {
        store,
        cipher: createTokenCipher(KEY),
        config: {
          clientId: 'google-id',
          clientSecret: 'google-secret',
          redirectUri: 'https://example.com/google',
          scopes: ['https://www.googleapis.com/auth/business.manage'],
          apiBaseUrl: googleServer.baseUrl,
          tokenUrl: googleServer.tokenUrl,
        },
        createClient: (accessToken: string) =>
          createGoogleBusinessClient({
            baseUrl: googleServer.baseUrl,
            tokenUrl: googleServer.tokenUrl,
            accessToken,
          }),
      };
      const {state} = await createOauthState(googleDeps, UID);
      const {handleOauthCallback} = await import('../src/oauth');
      await handleOauthCallback(googleDeps, {code: 'google-code', state});
      await listGoogleLocationsForAccount(googleDeps, CTX);
      await setSelectedLocations(googleDeps, UID, ['201']);

      const googleResult = await syncGoogleReviews(googleDeps, UID);
      expect(googleResult.synced).toBe(2);
      expect((await store.listReviews(UID)).filter((review) => review.platform === 'google')).toHaveLength(2);
    } finally {
      await googleServer.close();
    }
  });

  it('requires sign-in and App Check', async () => {
    await expect(
      listFacebookPages(deps, {auth: null, app: {appId: 'app-1'}}),
    ).rejects.toMatchObject({code: 'unauthenticated'});
    await expect(
      listFacebookPages(deps, {auth: {uid: UID}, app: null}),
    ).rejects.toMatchObject({code: 'permission-denied'});
  });
});
