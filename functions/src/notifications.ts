import type {ReviewRecord} from './accountTypes';

/**
 * Notification preferences and the quiet-hours / weekly-summary rules shared by the
 * scheduled jobs and the on-demand sync.
 */

export interface NotificationPrefs {
  pushEnabled: boolean;
  badReviewAlerts: boolean;
  weeklyDigest: boolean;
  quietHoursEnabled: boolean;
  /** 0-23, local to `timeZone`. */
  quietStartHour: number;
  quietEndHour: number;
  timeZone: string;
}

export const DEFAULT_PREFS: NotificationPrefs = {
  pushEnabled: true,
  badReviewAlerts: true,
  weeklyDigest: true,
  quietHoursEnabled: false,
  quietStartHour: 22,
  quietEndHour: 7,
  timeZone: 'UTC',
};

export function normalizePrefs(value: unknown): NotificationPrefs {
  const raw = (value ?? {}) as Partial<NotificationPrefs>;
  const clampHour = (hour: unknown, fallback: number) => {
    const parsed = Number(hour);
    return Number.isInteger(parsed) && parsed >= 0 && parsed <= 23 ? parsed : fallback;
  };
  return {
    pushEnabled: raw.pushEnabled ?? DEFAULT_PREFS.pushEnabled,
    badReviewAlerts: raw.badReviewAlerts ?? DEFAULT_PREFS.badReviewAlerts,
    weeklyDigest: raw.weeklyDigest ?? DEFAULT_PREFS.weeklyDigest,
    quietHoursEnabled: raw.quietHoursEnabled ?? DEFAULT_PREFS.quietHoursEnabled,
    quietStartHour: clampHour(raw.quietStartHour, DEFAULT_PREFS.quietStartHour),
    quietEndHour: clampHour(raw.quietEndHour, DEFAULT_PREFS.quietEndHour),
    timeZone: typeof raw.timeZone === 'string' && raw.timeZone ? raw.timeZone : DEFAULT_PREFS.timeZone,
  };
}

export function localHour(at: Date, timeZone: string): number {
  try {
    const formatted = new Intl.DateTimeFormat('en-US', {
      timeZone,
      hour: 'numeric',
      hour12: false,
    }).format(at);
    const hour = Number.parseInt(formatted, 10);
    return Number.isFinite(hour) ? hour % 24 : at.getUTCHours();
  } catch {
    return at.getUTCHours();
  }
}

/** Quiet hours may wrap midnight (22 → 07). */
export function isWithinQuietHours(prefs: NotificationPrefs, at: Date = new Date()): boolean {
  if (!prefs.quietHoursEnabled) return false;
  const hour = localHour(at, prefs.timeZone);
  const {quietStartHour: start, quietEndHour: end} = prefs;
  if (start === end) return true;
  return start < end ? hour >= start && hour < end : hour >= start || hour < end;
}

export function shouldSendBadReviewAlert(prefs: NotificationPrefs, at: Date = new Date()): boolean {
  return prefs.pushEnabled && prefs.badReviewAlerts && !isWithinQuietHours(prefs, at);
}

export function isBadReview(review: ReviewRecord): boolean {
  if (review.platform === 'facebook') return review.recommendation === 'negative';
  return review.rating !== null && review.rating <= 2;
}

export interface PushPayload {
  token: string;
  notification: {title: string; body: string};
  data: Record<string, string>;
}

export function buildBadReviewPayload(token: string, review: ReviewRecord): PushPayload {
  const rating = review.rating !== null ? `${review.rating}★` : 'Recommendation';
  return {
    token,
    notification: {
      title: 'New review needs attention',
      body: `${rating} · ${review.reviewerName ?? 'A customer'}: ${review.comment.slice(0, 80)}`,
    },
    data: {
      type: 'bad_review',
      reviewId: review.id,
      locationId: review.locationId,
      // FCM data payloads are strings only; the app opens this review directly.
      route: `review/${review.id}`,
    },
  };
}

export interface WeeklySummaryInput {
  reviews: ReviewRecord[];
  displayName: string;
}

export interface WeeklySummary {
  total: number;
  bad: number;
  averageRating: number | null;
  unreplied: number;
  title: string;
  body: string;
}

export function buildWeeklySummary(input: WeeklySummaryInput, sinceEpochMillis: number): WeeklySummary {
  const week = input.reviews.filter((review) => review.sourceCreatedAt >= sinceEpochMillis);
  const rated = week.filter((review) => review.rating !== null);
  const average = rated.length > 0
    ? Math.round((rated.reduce((sum, review) => sum + (review.rating ?? 0), 0) / rated.length) * 10) / 10
    : null;
  const bad = week.filter((review) => isBadReview(review)).length;
  const unreplied = week.filter((review) => !review.replyComment).length;
  return {
    total: week.length,
    bad,
    averageRating: average,
    unreplied,
    title: `${input.displayName}: weekly review summary`,
    body: [
      `${week.length} new reviews`,
      bad > 0 ? `${bad} need attention` : 'no urgent reviews',
      average !== null ? `average ${average}★` : null,
      unreplied > 0 ? `${unreleasedText(unreplied)}` : null,
    ].filter(Boolean).join(' · '),
  };
}

function unreleasedText(unreplied: number): string {
  return `${unreplied} awaiting a reply`;
}

export function buildWeeklySummaryPayload(token: string, summary: WeeklySummary): PushPayload {
  return {
    token,
    notification: {title: summary.title, body: summary.body},
    data: {
      type: 'weekly_summary',
      route: 'inbox',
      total: String(summary.total),
      bad: String(summary.bad),
    },
  };
}

export interface PushSender {
  send(payload: PushPayload): Promise<void>;
}
