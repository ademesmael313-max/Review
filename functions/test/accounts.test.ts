import {createTokenCipher} from '../src/crypto';
import {googleConfigFromEnv, type AccountDeps} from '../src/accountDeps';
import {createGoogleBusinessClient} from '../src/googleClient';
import {handleOauthCallback} from '../src/oauth';
import {syncReviews} from '../src/syncReviews';
import {deleteReply, listReplyStates, submitReply, updateReply} from '../src/replies';
import {listGoogleLocationsForAccount, setSelectedLocations} from '../src/accountHandlers';
import {InMemoryAccountStore, createMockGoogleServer, type MockGoogleServer} from './fakes';

const KEY = Buffer.alloc(32, 3).toString('base64');
const UID = 'user-1';
const CTX = {auth: {uid: UID}, app: {appId: 'app-1'}};

function buildDeps(store: InMemoryAccountStore, server: MockGoogleServer): AccountDeps {
  const config = {
    clientId: 'client-id',
    clientSecret: 'client-secret',
    redirectUri: 'https://example.com/callback',
    scopes: ['https://www.googleapis.com/auth/business.manage'],
    apiBaseUrl: server.baseUrl,
    tokenUrl: server.tokenUrl,
  };
  return {
    store,
    cipher: createTokenCipher(KEY),
    config,
    createClient: (accessToken: string) =>
      createGoogleBusinessClient({
        baseUrl: config.apiBaseUrl,
        tokenUrl: config.tokenUrl,
        accessToken,
        clientId: config.clientId,
        clientSecret: config.clientSecret,
      }),
  };
}

async function connect(store: InMemoryAccountStore, deps: AccountDeps, server: MockGoogleServer) {
  const {createOauthState} = await import('../src/oauth');
  const {state} = await createOauthState(deps, UID);
  await handleOauthCallback(deps, {code: 'auth-code', state});
  expect(store.connections.get(UID)?.refreshTokenEnc).toBeTruthy();
  return state;
}

describe('accounts, locations and replies against a mock Google server', () => {
  let store: InMemoryAccountStore;
  let server: MockGoogleServer;
  let deps: AccountDeps;

  beforeEach(async () => {
    store = new InMemoryAccountStore();
    server = await createMockGoogleServer();
    deps = buildDeps(store, server);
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

  it('stores the refresh token encrypted and rejects reused state', async () => {
    const state = await connect(store, deps, server);
    const connection = store.connections.get(UID);
    expect(connection?.refreshTokenEnc).not.toContain('mock-refresh-token');
    expect(deps.cipher.decrypt(connection!.refreshTokenEnc)).toBe('mock-refresh-token');
    await expect(handleOauthCallback(deps, {code: 'auth-code', state})).rejects.toThrow(/expired/i);
  });

  it('lists locations and keeps the owner selection', async () => {
    await connect(store, deps, server);
    const {locations} = await listGoogleLocationsForAccount(deps, CTX);
    expect(locations.map((location) => location.id)).toEqual(['201', '202']);

    const selected = await setSelectedLocations(deps, UID, ['202']);
    expect(selected.find((location) => location.id === '202')?.selected).toBe(true);

    const after = await listGoogleLocationsForAccount(deps, CTX);
    expect(after.locations.find((location) => location.id === '202')?.selected).toBe(true);
  });

  it('rejects location calls without a signed-in account or App Check', async () => {
    await expect(
      listGoogleLocationsForAccount(deps, {auth: null, app: {appId: 'app-1'}}),
    ).rejects.toMatchObject({code: 'unauthenticated'});
    await expect(
      listGoogleLocationsForAccount(deps, {auth: {uid: UID}, app: null}),
    ).rejects.toMatchObject({code: 'permission-denied'});
  });

  it('syncs reviews page by page for selected locations', async () => {
    await connect(store, deps, server);
    await listGoogleLocationsForAccount(deps, CTX);
    await setSelectedLocations(deps, UID, ['201', '202']);

    const result = await syncReviews(deps, UID);
    expect(result.locations).toBe(2);
    expect(result.pages).toBe(4); // two locations × two pages
    expect(result.synced).toBe(3);

    const reviews = await store.listReviews(UID);
    expect(reviews.map((review) => review.id).sort()).toEqual(['r1', 'r2', 'r3']);
    const french = reviews.find((review) => review.id === 'r3');
    expect(french?.comment).toContain('Le service');
    expect(french?.rating).toBe(4);
    expect(french?.replyStatus).toBe('pending');
  });

  it('refuses to sync without a selected location', async () => {
    await connect(store, deps, server);
    await expect(syncReviews(deps, UID)).rejects.toMatchObject({code: 'failed-precondition'});
  });

  it('approves and posts a reply to Google', async () => {
    await connect(store, deps, server);
    await listGoogleLocationsForAccount(deps, CTX);
    await setSelectedLocations(deps, UID, ['201']);
    await syncReviews(deps, UID);

    const outcome = await submitReply(deps, CTX, {
      reviewId: 'r1',
      comment: 'Thank you for the kind words — see you soon!',
    });
    expect(outcome.status).toBe('approved');
    expect(server.state.replyCalls).toEqual([
      {method: 'PUT', reviewName: 'accounts/100/locations/201/reviews/r1', comment: 'Thank you for the kind words — see you soon!'},
    ]);
    const review = await store.getReview(UID, 'r1');
    expect(review?.replyStatus).toBe('approved');
    expect(review?.replyComment).toContain('kind words');
  });

  it('rejects a refund offer with a reason and never calls Google', async () => {
    await connect(store, deps, server);
    await listGoogleLocationsForAccount(deps, CTX);
    await setSelectedLocations(deps, UID, ['201']);
    await syncReviews(deps, UID);

    const outcome = await submitReply(deps, CTX, {reviewId: 'r2', comment: 'We will refund you today.'});
    expect(outcome.status).toBe('rejected');
    expect(outcome.reason).toMatch(/refund/i);
    expect(server.state.replyCalls).toHaveLength(0);
    const review = await store.getReview(UID, 'r2');
    expect(review?.replyStatus).toBe('rejected');
    expect(review?.rejectionReason).toMatch(/refund/i);
  });

  it('keeps a pending reply with an error when Google fails', async () => {
    await connect(store, deps, server);
    await listGoogleLocationsForAccount(deps, CTX);
    await setSelectedLocations(deps, UID, ['201']);
    await syncReviews(deps, UID);
    server.state.failNextReply = 1;

    await expect(
      submitReply(deps, CTX, {reviewId: 'r1', comment: 'Thanks for visiting!'}),
    ).rejects.toMatchObject({code: 'unavailable'});
    const review = await store.getReview(UID, 'r1');
    expect(review?.replyStatus).toBe('pending');
    expect(review?.errorMessage).toMatch(/pending/i);
  });

  it('updates and deletes an approved reply', async () => {
    await connect(store, deps, server);
    await listGoogleLocationsForAccount(deps, CTX);
    await setSelectedLocations(deps, UID, ['201']);
    await syncReviews(deps, UID);
    await submitReply(deps, CTX, {reviewId: 'r1', comment: 'Thanks for visiting!'});

    const updated = await updateReply(deps, CTX, {reviewId: 'r1', comment: 'Thanks for visiting, come again!'});
    expect(updated.status).toBe('approved');
    expect(server.state.replyCalls.at(-1)?.comment).toBe('Thanks for visiting, come again!');

    const removed = await deleteReply(deps, CTX, {reviewId: 'r1'});
    expect(removed.status).toBe('pending');
    expect(server.state.replyCalls.at(-1)?.method).toBe('DELETE');
    expect((await store.getReview(UID, 'r1'))?.replyComment).toBeNull();
  });

  it('reports reply states with reasons', async () => {
    await connect(store, deps, server);
    await listGoogleLocationsForAccount(deps, CTX);
    await setSelectedLocations(deps, UID, ['201']);
    await syncReviews(deps, UID);
    await submitReply(deps, CTX, {reviewId: 'r1', comment: 'Thanks for visiting!'});
    await submitReply(deps, CTX, {reviewId: 'r2', comment: 'We will give you a free meal.'});

    const states = await listReplyStates(deps, CTX);
    expect(states).toHaveLength(2);
    expect(states.map((state) => state.status).sort()).toEqual(['approved', 'rejected']);
    const rejected = states.find((state) => state.status === 'rejected');
    expect(rejected?.reason).toMatch(/discount|free/i);
  });

  it('requires sign-in and App Check for every reply action', async () => {
    await expect(
      submitReply(deps, {auth: null, app: {appId: 'app-1'}}, {reviewId: 'r1', comment: 'hello there'}),
    ).rejects.toMatchObject({code: 'unauthenticated'});
    await expect(
      submitReply(deps, {auth: {uid: UID}, app: null}, {reviewId: 'r1', comment: 'hello there'}),
    ).rejects.toMatchObject({code: 'permission-denied'});
  });

  it('reads Google configuration from the environment', () => {
    const config = googleConfigFromEnv();
    expect(config.apiBaseUrl).toMatch(/^https?:\/\//);
    expect(config.scopes.length).toBeGreaterThan(0);
  });
});
