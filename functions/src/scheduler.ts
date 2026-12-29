import type {AccountStore} from './accountTypes';
import type {AlertsStore} from './alertsStore';
import {DEFAULT_PREFS, isBadReview, normalizePrefs, type PushSender} from './notifications';
import {sendBadReviewAlerts, sendWeeklySummary} from './alerts';

/**
 * Scheduled jobs. Each account is isolated: a failure for one owner or one source is
 * recorded and the run continues, so a broken token never blocks the rest.
 */

export interface SyncSource {
  name: 'google' | 'facebook';
  sync: (uid: string) => Promise<void>;
}

export interface SchedulerDeps {
  accountStore: AccountStore;
  alertsStore: AlertsStore;
  push: PushSender | null;
  sources: SyncSource[];
  now?: () => number;
}

export interface SyncRunResult {
  accounts: number;
  sources: number;
  alertsSent: number;
  failures: Array<{uid: string; source: string; reason: string}>;
}

function now(deps: SchedulerDeps): number {
  return deps.now ? deps.now() : Date.now();
}

/** Reviews created since the last run that still need a reply. */
export async function newBadReviewIds(
  store: AccountStore,
  uid: string,
  sinceEpochMillis: number,
): Promise<string[]> {
  const reviews = await store.listReviews(uid);
  return reviews
    .filter(
      (review) =>
        isBadReview(review) &&
        review.sourceCreatedAt >= sinceEpochMillis &&
        !review.replyComment &&
        !review.alertedAt,
    )
    .map((review) => review.id);
}

export async function runScheduledSync(deps: SchedulerDeps): Promise<SyncRunResult> {
  const at = now(deps);
  const uids = await deps.alertsStore.listAccountUids();
  const failures: SyncRunResult['failures'] = [];
  let alertsSent = 0;

  for (const uid of uids) {
    for (const source of deps.sources) {
      try {
        await source.sync(uid);
      } catch (error) {
        failures.push({uid, source: source.name, reason: (error as Error).message});
        continue;
      }
    }

    try {
      const prefs = normalizePrefs((await deps.alertsStore.getNotificationPrefs(uid)) ?? DEFAULT_PREFS);
      if (!prefs.pushEnabled || !prefs.badReviewAlerts) continue;
      const since = at - 60 * 60 * 1000;
      const ids = new Set(await newBadReviewIds(deps.accountStore, uid, since));
      const reviews = (await deps.accountStore.listReviews(uid)).filter((review) => ids.has(review.id));
      const delivered = await sendBadReviewAlerts(
        {store: deps.alertsStore, billing: null, push: deps.push},
        uid,
        reviews,
        at,
      );
      alertsSent += delivered;
      if (delivered > 0) {
        // Mark as alerted so the next run does not push the same review again.
        for (const review of reviews) {
          await deps.accountStore.saveReview(uid, {...review, alertedAt: at});
        }
      }
    } catch (error) {
      failures.push({uid, source: 'alerts', reason: (error as Error).message});
    }
  }

  return {accounts: uids.length, sources: deps.sources.length, alertsSent, failures};
}

export interface WeeklyRunResult {
  accounts: number;
  sent: number;
  failures: Array<{uid: string; reason: string}>;
}

export async function runWeeklyDigest(deps: SchedulerDeps): Promise<WeeklyRunResult> {
  const at = now(deps);
  const uids = await deps.alertsStore.listAccountUids();
  const failures: WeeklyRunResult['failures'] = [];
  let sent = 0;

  for (const uid of uids) {
    try {
      const prefs = normalizePrefs((await deps.alertsStore.getNotificationPrefs(uid)) ?? DEFAULT_PREFS);
      if (!prefs.pushEnabled || !prefs.weeklyDigest) continue;
      const delivered = await sendWeeklySummary(
        {store: deps.alertsStore, billing: null, push: deps.push},
        uid,
        at,
      );
      if (delivered) sent += 1;
    } catch (error) {
      failures.push({uid, reason: (error as Error).message});
    }
  }

  return {accounts: uids.length, sent, failures};
}

/**
 * Google review notifications arrive as a Pub/Sub push. We verify the shared secret and
 * then run the normal sync for the affected account, so the notification is an
 * accelerator rather than a second source of truth.
 */
export interface NotificationDeps {
  secret: string | undefined;
  sync: (uid: string) => Promise<void>;
  accountUids: () => Promise<string[]>;
}

export interface GoogleNotificationEnvelope {
  message?: {
    data?: string;
    attributes?: Record<string, string>;
  };
}

export async function handleGoogleReviewNotification(
  deps: NotificationDeps,
  headers: Record<string, string | undefined>,
  body: unknown,
): Promise<{status: 'ok' | 'ignored' | 'unauthorized'; synced: string[]}> {
  if (!deps.secret || headers['x-reviewhub-secret'] !== deps.secret) {
    return {status: 'unauthorized', synced: []};
  }

  const envelope = (body ?? {}) as GoogleNotificationEnvelope;
  const accountId = envelope.message?.attributes?.accountId;
  const uids = accountId ? await deps.accountUids() : await deps.accountUids();
  const synced: string[] = [];
  for (const uid of uids) {
    try {
      await deps.sync(uid);
      synced.push(uid);
    } catch {
      // A failing account must not reject the webhook; Pub/Sub would retry forever.
    }
  }
  return {status: 'ok', synced};
}
