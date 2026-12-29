import {handleGoogleReviewNotification, newBadReviewIds, runScheduledSync, runWeeklyDigest} from '../src/scheduler';
import type {SchedulerDeps} from '../src/scheduler';
import {InMemoryAccountStore} from './fakes';
import type {AlertsStore, StoredSubscription} from '../src/alertsStore';
import type {ReviewRecord} from '../src/accountTypes';

const DAY = 24 * 60 * 60 * 1000;

function review(overrides: Partial<ReviewRecord> = {}): ReviewRecord {
  return {
    id: 'r1',
    platform: 'google',
    locationId: '201',
    locationName: 'Downtown',
    googleReviewName: 'x',
    reviewerName: 'Ada',
    rating: 1,
    comment: 'Bad',
    recommendation: null,
    replyStatus: 'pending',
    replyComment: null,
    rejectionReason: null,
    errorMessage: null,
    sourceCreatedAt: Date.now() - 5 * 60 * 1000,
    updatedAt: Date.now(),
    ...overrides,
  };
}

class FakeAlertsStore implements AlertsStore {
  uids = ['owner-a', 'owner-b'];
  prefs = new Map<string, unknown>();
  tokens = new Map<string, string[]>();
  reviews = new Map<string, ReviewRecord[]>();

  async listAccountUids(): Promise<string[]> {
    return this.uids;
  }

  async getAccountSummary(uid: string) {
    return {uid, displayName: uid, email: `${uid}@example.com`, createdAt: Date.now()};
  }

  async getNotificationPrefs(uid: string) {
    return (this.prefs.get(uid) as never) ?? null;
  }

  async saveNotificationPrefs(uid: string, prefs: never): Promise<void> {
    this.prefs.set(uid, prefs);
  }

  async saveDeviceToken(uid: string, token: string): Promise<void> {
    this.tokens.set(uid, [...(this.tokens.get(uid) ?? []), token]);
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

  async saveSubscription(): Promise<void> {}

  async listSubscriptions(): Promise<StoredSubscription[]> {
    return [];
  }

  async getTrialEndsAt(): Promise<number> {
    return 0;
  }

  async listReviews(uid: string): Promise<ReviewRecord[]> {
    return this.reviews.get(uid) ?? [];
  }

  async getReview(uid: string, reviewId: string): Promise<ReviewRecord | null> {
    return (this.reviews.get(uid) ?? []).find((review) => review.id === reviewId) ?? null;
  }
}

describe('scheduled sync and digest', () => {
  let accounts: InMemoryAccountStore;
  let alerts: FakeAlertsStore;
  let sent: string[];

  beforeEach(() => {
    accounts = new InMemoryAccountStore();
    alerts = new FakeAlertsStore();
    sent = [];
  });

  const deps = (googleSync: (uid: string) => Promise<void>): SchedulerDeps => ({
    accountStore: accounts,
    alertsStore: alerts,
    push: {
      send: async (payload: {data: Record<string, string>}) => {
        sent.push(payload.data.reviewId ?? payload.data.type ?? 'unknown');
      },
    },
    sources: [{name: 'google', sync: googleSync}],
    now: () => Date.now(),
  });

  it('lists only new, bad, unanswered reviews', async () => {
    await accounts.saveReview('owner-a', review({id: 'new'}));
    await accounts.saveReview('owner-a', review({id: 'old', sourceCreatedAt: Date.now() - 2 * DAY}));
    await accounts.saveReview('owner-a', review({id: 'good', rating: 5}));
    await accounts.saveReview('owner-a', review({id: 'replied', replyComment: 'thanks'}));

    const ids = await newBadReviewIds(accounts, 'owner-a', Date.now() - DAY);
    expect(ids).toEqual(['new']);
  });

  it('keeps syncing other accounts when one source fails', async () => {
    await alerts.saveDeviceToken('owner-a', 'token-a');
    await alerts.saveDeviceToken('owner-b', 'token-b');
    await accounts.saveReview('owner-a', review({id: 'a-bad'}));
    await accounts.saveReview('owner-b', review({id: 'b-bad'}));

    const result = await runScheduledSync(
      deps(async (uid) => {
        if (uid === 'owner-a') throw new Error('token expired');
      }),
    );

    expect(result.accounts).toBe(2);
    expect(result.failures).toEqual([{uid: 'owner-a', source: 'google', reason: 'token expired'}]);
    // The healthy account still produced an alert for its bad review.
    expect(sent).toContain('b-bad');
    expect(result.alertsSent).toBeGreaterThan(0);
  });

  it('does not alert the same review twice', async () => {
    await alerts.saveDeviceToken('owner-b', 'token-b');
    await accounts.saveReview('owner-b', review({id: 'b-bad'}));

    const first = await runScheduledSync(deps(async () => undefined));
    expect(first.alertsSent).toBe(1);

    const second = await runScheduledSync(deps(async () => undefined));
    expect(second.alertsSent).toBe(0);
    expect((await accounts.getReview('owner-b', 'b-bad'))?.alertedAt).toBeGreaterThan(0);
  });

  it('honours quiet hours and opt-outs per account', async () => {
    await alerts.saveDeviceToken('owner-a', 'token-a');
    await alerts.prefs.set('owner-a', {pushEnabled: false});
    await accounts.saveReview('owner-a', review({id: 'a-bad'}));

    const result = await runScheduledSync(deps(async () => undefined));
    expect(result.alertsSent).toBe(0);
    expect(sent).toEqual([]);
  });

  it('sends a weekly digest only to opted-in accounts', async () => {
    await alerts.saveDeviceToken('owner-a', 'token-a');
    await alerts.saveDeviceToken('owner-b', 'token-b');
    await alerts.prefs.set('owner-b', {pushEnabled: true, weeklyDigest: false});
    alerts.reviews.set('owner-a', [review({id: 'a', sourceCreatedAt: Date.now() - DAY})]);
    alerts.reviews.set('owner-b', [review({id: 'b', sourceCreatedAt: Date.now() - DAY})]);

    const result = await runWeeklyDigest(deps(async () => undefined));
    expect(result.sent).toBe(1);
    expect(sent).toEqual(['weekly_summary']);
  });

  it('rejects Google notification webhooks without the shared secret', async () => {
    const result = await handleGoogleReviewNotification(
      {secret: 's3cret', sync: async () => undefined, accountUids: async () => ['owner-a']},
      {},
      {message: {data: 'eyJhY2NvdW50SWQiOiJ4In0='}},
    );
    expect(result.status).toBe('unauthorized');
  });

  it('syncs every account for an authorised Google notification', async () => {
    const synced: string[] = [];
    const result = await handleGoogleReviewNotification(
      {secret: 's3cret', sync: async (uid) => void synced.push(uid), accountUids: async () => ['owner-a', 'owner-b']},
      {'x-reviewhub-secret': 's3cret'},
      {message: {attributes: {accountId: '100'}}},
    );
    expect(result.status).toBe('ok');
    expect(synced).toEqual(['owner-a', 'owner-b']);
  });
});
