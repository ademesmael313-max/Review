import {createServer} from 'node:http';
import {generateKeyPair} from 'node:crypto';
import type {AddressInfo} from 'node:net';
import {
  getAlertSettings,
  registerDeviceToken,
  resolveAccountEntitlement,
  sendBadReviewAlerts,
  sendWeeklySummary,
  setAlertSettings,
  verifyPurchase,
} from '../src/alerts';
import {DEFAULT_BILLING_CONFIG, PlayBillingProvider, type BillingProvider} from '../src/billing';
import {DEFAULT_PREFS, buildBadReviewPayload, buildWeeklySummary, isWithinQuietHours} from '../src/notifications';
import type {AlertsDeps} from '../src/alerts';
import type {AlertsStore, StoredSubscription} from '../src/alertsStore';
import type {ReviewRecord} from '../src/accountTypes';

const UID = 'user-1';
const CTX = {auth: {uid: UID}, app: {appId: 'app-1'}};
const DAY = 24 * 60 * 60 * 1000;

function review(overrides: Partial<ReviewRecord> = {}): ReviewRecord {
  return {
    id: 'r1',
    platform: 'google',
    locationId: '201',
    locationName: 'Downtown',
    googleReviewName: 'accounts/1/locations/201/reviews/r1',
    reviewerName: 'Ada',
    rating: 1,
    comment: 'Cold coffee',
    recommendation: null,
    replyStatus: 'pending',
    replyComment: null,
    rejectionReason: null,
    errorMessage: null,
    sourceCreatedAt: Date.now() - 10 * 60 * 1000,
    updatedAt: Date.now(),
    ...overrides,
  };
}

class FakeAlertsStore implements AlertsStore {
  uids = [UID];
  prefs = new Map<string, unknown>();
  tokens = new Map<string, string[]>();
  subscriptions = new Map<string, StoredSubscription[]>();
  reviews = new Map<string, ReviewRecord[]>();
  trialEndsAt = 0;

  async listAccountUids(): Promise<string[]> {
    return this.uids;
  }

  async getAccountSummary(uid: string) {
    return {uid, displayName: 'ReviewHub Café', email: 'owner@example.com', createdAt: Date.now() - 30 * DAY};
  }

  async getNotificationPrefs(uid: string) {
    return (this.prefs.get(uid) as never) ?? null;
  }

  async saveNotificationPrefs(uid: string, prefs: never): Promise<void> {
    this.prefs.set(uid, prefs);
  }

  async saveDeviceToken(uid: string, token: string): Promise<void> {
    const list = this.tokens.get(uid) ?? [];
    if (!list.includes(token)) this.tokens.set(uid, [...list, token]);
  }

  async listDeviceTokens(uid: string): Promise<string[]> {
    return this.tokens.get(uid) ?? [];
  }

  async removeDeviceToken(uid: string, token: string): Promise<void> {
    this.tokens.set(uid, (this.tokens.get(uid) ?? []).filter((item) => item !== token));
  }

  async getBillingConfig() {
    return null;
  }

  async saveSubscription(uid: string, subscription: StoredSubscription): Promise<void> {
    const list = (this.subscriptions.get(uid) ?? []).filter(
      (item) => item.purchaseToken !== subscription.purchaseToken,
    );
    this.subscriptions.set(uid, [...list, subscription]);
  }

  async listSubscriptions(uid: string): Promise<StoredSubscription[]> {
    return this.subscriptions.get(uid) ?? [];
  }

  async getTrialEndsAt(): Promise<number> {
    return this.trialEndsAt;
  }

  async listReviews(uid: string): Promise<ReviewRecord[]> {
    return this.reviews.get(uid) ?? [];
  }

  async getReview(uid: string, reviewId: string): Promise<ReviewRecord | null> {
    return (this.reviews.get(uid) ?? []).find((review) => review.id === reviewId) ?? null;
  }
}

class RecordingPush {
  payloads: Array<{token: string; data: Record<string, string>; title: string}> = [];

  async send(payload: {token: string; notification: {title: string}; data: Record<string, string>}): Promise<void> {
    this.payloads.push({token: payload.token, data: payload.data, title: payload.notification.title});
  }
}

describe('alerts', () => {
  let store: FakeAlertsStore;
  let push: RecordingPush;

  beforeEach(() => {
    store = new FakeAlertsStore();
    push = new RecordingPush();
  });

  const deps = (): AlertsDeps => ({store, billing: null, push, now: () => Date.now()});

  it('applies quiet hours that wrap midnight', () => {
    const prefs = {...DEFAULT_PREFS, quietHoursEnabled: true, quietStartHour: 22, quietEndHour: 7, timeZone: 'UTC'};
    expect(isWithinQuietHours(prefs, new Date('2026-01-05T23:30:00Z'))).toBe(true);
    expect(isWithinQuietHours(prefs, new Date('2026-01-05T03:00:00Z'))).toBe(true);
    expect(isWithinQuietHours(prefs, new Date('2026-01-05T12:00:00Z'))).toBe(false);
    expect(isWithinQuietHours({...prefs, quietHoursEnabled: false}, new Date('2026-01-05T23:30:00Z'))).toBe(false);
  });

  it('suppresses bad-review pushes during quiet hours but sends otherwise', async () => {
    store.reviews.set(UID, [review()]);
    await registerDeviceToken(deps(), CTX, {token: 'device-1', platform: 'android'});

    const at = Date.UTC(2026, 0, 5, 12, 0, 0);
    await sendBadReviewAlerts(deps(), UID, [review()], at);
    expect(push.payloads).toHaveLength(1);
    expect(push.payloads[0].data.reviewId).toBe('r1');
    expect(push.payloads[0].data.route).toBe('review/r1');

    push.payloads.length = 0;
    await setAlertSettings(deps(), CTX, {
      quietHoursEnabled: true,
      quietStartHour: 0,
      quietEndHour: 23,
      timeZone: 'UTC',
    });
    await sendBadReviewAlerts(deps(), UID, [review()], at);
    expect(push.payloads).toHaveLength(0);
  });

  it('stores alert settings and clamps quiet hours', async () => {
    const result = await setAlertSettings(deps(), CTX, {
      weeklyDigest: false,
      quietStartHour: 99,
      quietEndHour: -3,
      timeZone: 'Africa/Addis_Ababa',
    });
    expect(result.prefs.quietStartHour).toBe(DEFAULT_PREFS.quietStartHour);
    expect(result.prefs.quietEndHour).toBe(DEFAULT_PREFS.quietEndHour);
    expect(result.prefs.weeklyDigest).toBe(false);
    expect(result.prefs.timeZone).toBe('Africa/Addis_Ababa');

    const read = await getAlertSettings(deps(), CTX);
    expect(read.prefs.weeklyDigest).toBe(false);
  });

  it('builds a weekly summary from the last seven days', () => {
    const now = Date.now();
    const summary = buildWeeklySummary(
      {
        displayName: 'Café',
        reviews: [
          review({id: 'old', sourceCreatedAt: now - 10 * DAY}),
          review({id: 'a', rating: 5, sourceCreatedAt: now - DAY}),
          review({id: 'b', rating: 1, sourceCreatedAt: now - 2 * DAY}),
          review({id: 'c', rating: 4, replyComment: 'Thanks', sourceCreatedAt: now - 3 * DAY}),
        ],
      },
      now - 7 * DAY,
    );
    expect(summary.total).toBe(3);
    expect(summary.bad).toBe(1);
    expect(summary.averageRating).toBe(3.3);
    expect(summary.unreplied).toBe(2);
    expect(summary.title).toContain('Café');
  });

  it('sends a weekly digest only when enabled', async () => {
    store.reviews.set(UID, [review({id: 'a', sourceCreatedAt: Date.now() - DAY})]);
    await registerDeviceToken(deps(), CTX, {token: 'device-1', platform: 'android'});
    expect(await sendWeeklySummary(deps(), UID)).toBe(true);
    expect(push.payloads[0].data.type).toBe('weekly_summary');

    push.payloads.length = 0;
    await setAlertSettings(deps(), CTX, {weeklyDigest: false});
    expect(await sendWeeklySummary(deps(), UID)).toBe(false);
    expect(push.payloads).toHaveLength(0);
  });

  it('requires sign-in and App Check', async () => {
    await expect(
      registerDeviceToken(deps(), {auth: null, app: {appId: 'app-1'}}, {token: 'x'}),
    ).rejects.toMatchObject({code: 'unauthenticated'});
    await expect(
      registerDeviceToken(deps(), {auth: {uid: UID}, app: null}, {token: 'x'}),
    ).rejects.toMatchObject({code: 'permission-denied'});
  });
});

describe('billing verification', () => {
  let server: {close: () => Promise<void>; baseUrl: string} | null = null;
  let provider: BillingProvider;
  let store: FakeAlertsStore;

  beforeAll(async () => {
    const privateKey = await new Promise<string>((resolve, reject) => {
      generateKeyPair('rsa', {modulusLength: 2048}, (error, _publicKey, privatePem) => {
        if (error) reject(error);
        else resolve(privatePem.export({type: 'pkcs8', format: 'pem'}).toString());
      });
    });

    const serviceAccount = JSON.stringify({client_email: 'play@example.iam.gserviceaccount.com', private_key: privateKey});
    const httpServer = createServer((request, response) => {
      const url = new URL(request.url ?? '/', 'http://127.0.0.1');
      if (url.pathname === '/token') {
        const body = JSON.stringify({access_token: 'play-access-token', expires_in: 3600});
        response.writeHead(200, {'content-type': 'application/json'});
        response.end(body);
        return;
      }
      if (url.pathname.includes('/purchases/subscriptions/reviewhub_locations_3/tokens/')) {
        const body = JSON.stringify({
          orderId: 'GPA.1234',
          subscriptionState: 'SUBSCRIPTION_STATE_ACTIVE',
          acknowledgementState: 1,
          lineItems: [
            {
              productId: 'reviewhub_locations_3',
              expiryTime: new Date(Date.now() + 30 * DAY).toISOString(),
              autoRenewingPlan: {autoRenewEnabled: true},
            },
          ],
        });
        response.writeHead(200, {'content-type': 'application/json'});
        response.end(body);
        return;
      }
      if (url.pathname.includes('/purchases/subscriptions/reviewhub_locations_1/tokens/')) {
        const body = JSON.stringify({
          orderId: 'GPA.9999',
          subscriptionState: 'SUBSCRIPTION_STATE_EXPIRED',
          acknowledgementState: 1,
          lineItems: [
            {
              productId: 'reviewhub_locations_1',
              expiryTime: new Date(Date.now() - DAY).toISOString(),
              autoRenewingPlan: {autoRenewEnabled: false},
            },
          ],
        });
        response.writeHead(200, {'content-type': 'application/json'});
        response.end(body);
        return;
      }
      response.writeHead(404, {'content-type': 'application/json'});
      response.end(JSON.stringify({error: {message: 'not found'}}));
    });

    await new Promise<void>((resolve) => httpServer.listen(0, '127.0.0.1', resolve));
    const address = httpServer.address() as AddressInfo;
    const baseUrl = `http://127.0.0.1:${address.port}`;
    server = {baseUrl, close: () => new Promise<void>((resolve) => httpServer.close(() => resolve()))};

    provider = new PlayBillingProvider({
      packageName: 'com.reviewhub.app',
      serviceAccount: {
        clientEmail: 'play@example.iam.gserviceaccount.com',
        privateKey,
      },
      tokenUrl: `${baseUrl}/token`,
      apiBaseUrl: baseUrl,
    });
    void serviceAccount;
  });

  afterAll(async () => {
    await server?.close();
  });

  beforeEach(() => {
    store = new FakeAlertsStore();
  });

  it('verifies a purchase and grants the tier', async () => {
    const deps: AlertsDeps = {store, billing: provider, push: null, now: () => Date.now()};
    const result = await verifyPurchase(deps, CTX, {
      purchaseToken: 'token-active',
      productId: 'reviewhub_locations_3',
    });
    expect(result.subscription.state).toBe('active');
    expect(result.entitlement.tier).toBe('locations_3');
    expect(result.entitlement.locations).toBe(3);
    expect(result.entitlement.trialActive).toBe(false);
    expect(store.subscriptions.get(UID)).toHaveLength(1);
  });

  it('does not grant an entitlement for an expired subscription', async () => {
    const deps: AlertsDeps = {store, billing: provider, push: null, now: () => Date.now()};
    const result = await verifyPurchase(deps, CTX, {
      purchaseToken: 'token-expired',
      productId: 'reviewhub_locations_1',
    });
    expect(result.subscription.state).toBe('expired');
    expect(result.entitlement.tier).toBeNull();
    expect(result.entitlement.locations).toBe(0);
  });

  it('falls back to the free trial until it ends', async () => {
    const deps: AlertsDeps = {store, billing: provider, push: null, now: () => Date.now()};
    store.trialEndsAt = Date.now() + 3 * DAY;
    const active = await resolveAccountEntitlement(deps, UID, DEFAULT_BILLING_CONFIG);
    expect(active.tier).toBe('trial');
    expect(active.locations).toBe(3);

    store.trialEndsAt = Date.now() - DAY;
    const ended = await resolveAccountEntitlement(deps, UID, DEFAULT_BILLING_CONFIG);
    expect(ended.tier).toBeNull();
  });

  it('rejects unknown products and missing billing configuration', async () => {
    const deps: AlertsDeps = {store, billing: provider, push: null};
    await expect(
      verifyPurchase(deps, CTX, {purchaseToken: 'token-active', productId: 'unknown'}),
    ).rejects.toMatchObject({code: 'invalid-argument'});
    await expect(
      verifyPurchase({...deps, billing: null}, CTX, {purchaseToken: 'x', productId: 'reviewhub_locations_1'}),
    ).rejects.toMatchObject({code: 'failed-precondition'});
  });

  it('keeps prices out of the plan list', () => {
    const payload = buildBadReviewPayload('token', review());
    expect(payload.data.route).toBe('review/r1');
    expect(JSON.stringify(DEFAULT_BILLING_CONFIG.plans)).not.toMatch(/price/i);
  });
});
