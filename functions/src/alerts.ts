import {HttpsError} from 'firebase-functions/v2/https';
import type {ReviewRecord} from './accountTypes';
import type {AlertsStore} from './alertsStore';
import type {BillingConfig, BillingProvider, Entitlement, PlanDefinition, VerifiedSubscription} from './billing';
import {DEFAULT_BILLING_CONFIG, resolveEntitlement, normalizeBillingConfig} from './billing';
import {
  DEFAULT_PREFS,
  buildBadReviewPayload,
  buildWeeklySummary,
  buildWeeklySummaryPayload,
  isBadReview,
  normalizePrefs,
  shouldSendBadReviewAlert,
  type NotificationPrefs,
  type PushSender,
} from './notifications';
import {toStoredSubscription} from './alertsStore';

export interface AlertsDeps {
  store: AlertsStore;
  billing: BillingProvider | null;
  push: PushSender | null;
  now?: () => number;
}

export interface AlertsContext {
  auth?: {uid: string} | null;
  app?: {appId: string} | null;
}

function requireAccount(ctx: AlertsContext): string {
  if (!ctx.auth?.uid) throw new HttpsError('unauthenticated', 'Sign in to continue.');
  if (!ctx.app?.appId) throw new HttpsError('permission-denied', 'App Check verification is required.');
  return ctx.auth.uid;
}

function now(deps: AlertsDeps): number {
  return deps.now ? deps.now() : Date.now();
}

export async function registerDeviceToken(
  deps: AlertsDeps,
  ctx: AlertsContext,
  input: {token?: unknown; platform?: unknown},
): Promise<{registered: boolean}> {
  const uid = requireAccount(ctx);
  const token = typeof input?.token === 'string' ? input.token.trim() : '';
  if (!token || token.length > 4096) throw new HttpsError('invalid-argument', 'A device token is required.');
  const platform = input?.platform === 'ios' ? 'ios' : 'android';
  await deps.store.saveDeviceToken(uid, token, platform);
  return {registered: true};
}

export async function unregisterDeviceToken(
  deps: AlertsDeps,
  ctx: AlertsContext,
  input: {token?: unknown},
): Promise<{registered: boolean}> {
  const uid = requireAccount(ctx);
  const token = typeof input?.token === 'string' ? input.token.trim() : '';
  if (!token) throw new HttpsError('invalid-argument', 'A device token is required.');
  await deps.store.removeDeviceToken(uid, token);
  return {registered: false};
}

export async function getAlertSettings(deps: AlertsDeps, ctx: AlertsContext): Promise<{prefs: NotificationPrefs}> {
  const uid = requireAccount(ctx);
  const stored = await deps.store.getNotificationPrefs(uid);
  return {prefs: normalizePrefs(stored ?? DEFAULT_PREFS)};
}

export async function setAlertSettings(
  deps: AlertsDeps,
  ctx: AlertsContext,
  input: Partial<NotificationPrefs>,
): Promise<{prefs: NotificationPrefs}> {
  const uid = requireAccount(ctx);
  const existing = normalizePrefs((await deps.store.getNotificationPrefs(uid)) ?? DEFAULT_PREFS);
  const merged = normalizePrefs({...existing, ...(input ?? {})});
  await deps.store.saveNotificationPrefs(uid, merged);
  return {prefs: merged};
}

export async function getBillingConfig(deps: AlertsDeps): Promise<BillingConfig> {
  const stored = await deps.store.getBillingConfig();
  return normalizeBillingConfig(stored ?? DEFAULT_BILLING_CONFIG);
}

export interface PlanView {
  productId: string;
  tier: string;
  locations: number;
  trialDays: number;
}

export async function getBillingPlans(
  deps: AlertsDeps,
  ctx: AlertsContext,
): Promise<{plans: PlanView[]; entitlement: Entitlement; billingAvailable: boolean}> {
  const uid = requireAccount(ctx);
  const config = await getBillingConfig(deps);
  const entitlement = await resolveAccountEntitlement(deps, uid, config);
  return {
    // Prices are never returned: Play supplies localized prices from these product ids.
    plans: config.plans.map((plan: PlanDefinition) => ({
      productId: plan.productId,
      tier: plan.tier,
      locations: plan.locations,
      trialDays: plan.trialDays,
    })),
    entitlement,
    billingAvailable: deps.billing !== null,
  };
}

export async function resolveAccountEntitlement(
  deps: AlertsDeps,
  uid: string,
  config: BillingConfig,
): Promise<Entitlement> {
  const stored = await deps.store.listSubscriptions(uid);
  const trialEndsAt = await deps.store.getTrialEndsAt(uid);
  return resolveEntitlement(
    stored.map((subscription) => ({
      purchaseToken: subscription.purchaseToken,
      productId: subscription.productId,
      orderId: subscription.orderId,
      state: subscription.state as VerifiedSubscription['state'],
      expiryTime: subscription.expiryTime,
      autoRenewing: subscription.autoRenewing,
      acknowledged: true,
      raw: null,
    })),
    config,
    trialEndsAt,
    now(deps),
  );
}

export async function verifyPurchase(
  deps: AlertsDeps,
  ctx: AlertsContext,
  input: {purchaseToken?: unknown; productId?: unknown},
): Promise<{entitlement: Entitlement; subscription: VerifiedSubscription}> {
  const uid = requireAccount(ctx);
  const purchaseToken = typeof input?.purchaseToken === 'string' ? input.purchaseToken.trim() : '';
  const productId = typeof input?.productId === 'string' ? input.productId.trim() : '';
  if (!purchaseToken) throw new HttpsError('invalid-argument', 'purchaseToken is required.');
  if (!productId) throw new HttpsError('invalid-argument', 'productId is required.');
  if (!deps.billing) throw new HttpsError('failed-precondition', 'Billing is not configured.');

  const config = await getBillingConfig(deps);
  if (!config.plans.some((plan) => plan.productId === productId)) {
    throw new HttpsError('invalid-argument', 'Unknown product.');
  }

  const subscription = await deps.billing.verifySubscription(purchaseToken, productId);
  await deps.store.saveSubscription(uid, toStoredSubscription(subscription));
  return {entitlement: await resolveAccountEntitlement(deps, uid, config), subscription};
}

export async function restorePurchases(
  deps: AlertsDeps,
  ctx: AlertsContext,
  input: {purchases?: unknown},
): Promise<{entitlement: Entitlement; restored: string[]}> {
  const uid = requireAccount(ctx);
  const purchases = Array.isArray(input?.purchases) ? input.purchases : [];
  if (!deps.billing) throw new HttpsError('failed-precondition', 'Billing is not configured.');

  const config = await getBillingConfig(deps);
  const restored: string[] = [];
  for (const item of purchases) {
    const candidate = (item ?? {}) as {purchaseToken?: unknown; productId?: unknown};
    const purchaseToken = typeof candidate.purchaseToken === 'string' ? candidate.purchaseToken : '';
    const productId = typeof candidate.productId === 'string' ? candidate.productId : '';
    if (!purchaseToken || !productId) continue;
    if (!config.plans.some((plan) => plan.productId === productId)) continue;
    try {
      const subscription = await deps.billing.verifySubscription(purchaseToken, productId);
      await deps.store.saveSubscription(uid, toStoredSubscription(subscription));
      restored.push(productId);
    } catch {
      // A stale token must not block the rest of the restore.
    }
  }
  return {entitlement: await resolveAccountEntitlement(deps, uid, config), restored};
}

export async function getEntitlement(deps: AlertsDeps, ctx: AlertsContext): Promise<Entitlement> {
  const uid = requireAccount(ctx);
  return resolveAccountEntitlement(deps, uid, await getBillingConfig(deps));
}

/** Sends one push per new bad review to every registered device for the account. */
export async function sendBadReviewAlerts(
  deps: AlertsDeps,
  uid: string,
  reviews: ReviewRecord[],
  at: number = now(deps),
): Promise<number> {
  if (!deps.push || reviews.length === 0) return 0;
  const prefs = normalizePrefs((await deps.store.getNotificationPrefs(uid)) ?? DEFAULT_PREFS);
  if (!shouldSendBadReviewAlert(prefs, new Date(at))) return 0;

  const tokens = await deps.store.listDeviceTokens(uid);
  if (tokens.length === 0) return 0;

  let sent = 0;
  for (const review of reviews) {
    if (!isBadReview(review)) continue;
    for (const token of tokens) {
      try {
        await deps.push.send(buildBadReviewPayload(token, review));
        sent += 1;
      } catch {
        // A dead token must not stop the remaining alerts; the client re-registers.
      }
    }
  }
  return sent;
}

export async function sendWeeklySummary(deps: AlertsDeps, uid: string, at: number = now(deps)): Promise<boolean> {
  if (!deps.push) return false;
  const prefs = normalizePrefs((await deps.store.getNotificationPrefs(uid)) ?? DEFAULT_PREFS);
  if (!prefs.pushEnabled || !prefs.weeklyDigest) return false;

  const tokens = await deps.store.listDeviceTokens(uid);
  if (tokens.length === 0) return false;

  const account = await deps.store.getAccountSummary(uid);
  const reviews = await deps.store.listReviews(uid);
  const summary = buildWeeklySummary(
    {reviews, displayName: account?.displayName ?? account?.email ?? 'Your account'},
    at - 7 * 24 * 60 * 60 * 1000,
  );

  let sent = false;
  for (const token of tokens) {
    try {
      await deps.push.send(buildWeeklySummaryPayload(token, summary));
      sent = true;
    } catch {
      // Ignore per-device failures.
    }
  }
  return sent;
}


