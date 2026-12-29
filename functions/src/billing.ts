import {createSign} from 'node:crypto';

/**
 * Server-side purchase verification for Google Play Billing.
 *
 * Prices never appear here or in the app: Play supplies localized prices, and the store
 * configuration (Firestore `billing/config`) supplies product ids, tiers and trial length.
 */

export type PlanTier = 'trial' | 'locations_1' | 'locations_3' | 'locations_10';

export interface PlanDefinition {
  productId: string;
  tier: PlanTier;
  locations: number;
  trialDays: number;
}

export interface BillingConfig {
  packageName: string;
  plans: PlanDefinition[];
  defaultTrialDays: number;
}

export const DEFAULT_BILLING_CONFIG: BillingConfig = {
  packageName: process.env.ANDROID_PACKAGE_NAME ?? 'com.reviewhub.app',
  defaultTrialDays: 14,
  plans: [
    {productId: 'reviewhub_locations_1', tier: 'locations_1', locations: 1, trialDays: 14},
    {productId: 'reviewhub_locations_3', tier: 'locations_3', locations: 3, trialDays: 14},
    {productId: 'reviewhub_locations_10', tier: 'locations_10', locations: 10, trialDays: 14},
  ],
};

export function normalizeBillingConfig(value: unknown): BillingConfig {
  const raw = (value ?? {}) as Partial<BillingConfig>;
  const plans = Array.isArray(raw.plans) && raw.plans.length > 0
    ? raw.plans
        .filter((plan): plan is PlanDefinition => Boolean(plan) && typeof plan.productId === 'string')
        .map((plan) => ({
          productId: plan.productId,
          tier: plan.tier ?? 'locations_1',
          locations: Math.max(1, Number(plan.locations ?? 1)),
          trialDays: Number(plan.trialDays ?? raw.defaultTrialDays ?? DEFAULT_BILLING_CONFIG.defaultTrialDays),
        }))
    : DEFAULT_BILLING_CONFIG.plans;
  return {
    packageName: raw.packageName || DEFAULT_BILLING_CONFIG.packageName,
    defaultTrialDays: Number(raw.defaultTrialDays ?? DEFAULT_BILLING_CONFIG.defaultTrialDays),
    plans,
  };
}

export type SubscriptionState = 'active' | 'grace' | 'paused' | 'canceled' | 'expired' | 'pending';

export interface VerifiedSubscription {
  purchaseToken: string;
  productId: string;
  orderId: string | null;
  state: SubscriptionState;
  expiryTime: number;
  autoRenewing: boolean;
  acknowledged: boolean;
  raw: unknown;
}

export interface BillingProvider {
  verifySubscription(purchaseToken: string, productId: string): Promise<VerifiedSubscription>;
}

export function mapSubscriptionState(raw: string | undefined): SubscriptionState {
  switch (raw) {
    case 'SUBSCRIPTION_STATE_ACTIVE':
      return 'active';
    case 'SUBSCRIPTION_STATE_IN_GRACE_PERIOD':
      return 'grace';
    case 'SUBSCRIPTION_STATE_ON_HOLD':
    case 'SUBSCRIPTION_STATE_PAUSED':
      return 'paused';
    case 'SUBSCRIPTION_STATE_CANCELED':
      return 'canceled';
    case 'SUBSCRIPTION_STATE_PENDING':
      return 'pending';
    case 'SUBSCRIPTION_STATE_EXPIRED':
    default:
      return 'expired';
  }
}

export function isEntitled(subscription: VerifiedSubscription, at: number = Date.now()): boolean {
  if (subscription.state === 'active' || subscription.state === 'grace') {
    return subscription.expiryTime === 0 || subscription.expiryTime > at;
  }
  if (subscription.state === 'canceled') {
    // Canceled subscriptions keep running until the period ends.
    return subscription.expiryTime === 0 || subscription.expiryTime > at;
  }
  return false;
}

export interface ServiceAccount {
  clientEmail: string;
  privateKey: string;
}

export function parseServiceAccount(json: string | undefined | null): ServiceAccount {
  if (!json) throw new Error('PLAY_SERVICE_ACCOUNT_JSON is not configured.');
  let parsed: {client_email?: string; private_key?: string};
  try {
    parsed = JSON.parse(json) as {client_email?: string; private_key?: string};
  } catch {
    throw new Error('PLAY_SERVICE_ACCOUNT_JSON is not valid JSON.');
  }
  if (!parsed.client_email || !parsed.private_key) {
    throw new Error('PLAY_SERVICE_ACCOUNT_JSON must include client_email and private_key.');
  }
  return {clientEmail: parsed.client_email, privateKey: parsed.private_key.replace(/\\n/g, '\n')};
}

export function createJwtAssertion(account: ServiceAccount, now: number = Date.now()): string {
  const header = Buffer.from(JSON.stringify({alg: 'RS256', typ: 'JWT'})).toString('base64url');
  const claims = Buffer.from(
    JSON.stringify({
      iss: account.clientEmail,
      scope: 'https://www.googleapis.com/auth/androidpublisher',
      aud: 'https://oauth2.googleapis.com/token',
      iat: Math.floor(now / 1000),
      exp: Math.floor(now / 1000) + 3600,
    }),
  ).toString('base64url');
  const signer = createSign('RSA-SHA256');
  signer.update(`${header}.${claims}`);
  signer.end();
  const signature = signer.sign(account.privateKey, 'base64url');
  return `${header}.${claims}.${signature}`;
}

export interface PlayBillingOptions {
  packageName: string;
  serviceAccount: ServiceAccount;
  tokenUrl?: string;
  apiBaseUrl?: string;
  fetchImpl?: typeof fetch;
  timeoutMs?: number;
}

export class PlayBillingProvider implements BillingProvider {
  private readonly tokenUrl: string;
  private readonly apiBaseUrl: string;
  private readonly fetchImpl: typeof fetch;
  private readonly timeoutMs: number;
  private cachedToken: {value: string; expiresAt: number} | null = null;

  constructor(private readonly options: PlayBillingOptions) {
    this.tokenUrl = options.tokenUrl ?? 'https://oauth2.googleapis.com/token';
    this.apiBaseUrl = (options.apiBaseUrl ?? 'https://androidpublisher.googleapis.com').replace(/\/$/, '');
    this.fetchImpl = options.fetchImpl ?? fetch;
    this.timeoutMs = options.timeoutMs ?? 15_000;
  }

  async verifySubscription(purchaseToken: string, productId: string): Promise<VerifiedSubscription> {
    const accessToken = await this.accessToken();
    const url =
      `${this.apiBaseUrl}/androidpublisher/v3/applications/${encodeURIComponent(this.options.packageName)}` +
      `/purchases/subscriptions/${encodeURIComponent(productId)}/tokens/${encodeURIComponent(purchaseToken)}`;

    const response = await this.fetchImpl(url, {
      headers: {authorization: `Bearer ${accessToken}`},
      signal: AbortSignal.timeout(this.timeoutMs),
    });
    if (!response.ok) {
      const body = await response.text().catch(() => '');
      throw new Error(`Google Play verification failed (${response.status}): ${body.slice(0, 200)}`);
    }
    const payload = (await response.json()) as {
      orderId?: string;
      expiryTime?: string;
      autoRenewing?: boolean;
      acknowledgementState?: number;
      subscriptionState?: string;
      lineItems?: Array<{productId?: string; expiryTime?: string; autoRenewingPlan?: {autoRenewEnabled?: boolean}}>;
    };
    const lineItem = payload.lineItems?.[0];
    const expiry = payload.expiryTime ?? lineItem?.expiryTime;
    return {
      purchaseToken,
      productId: lineItem?.productId ?? productId,
      orderId: payload.orderId ?? null,
      state: mapSubscriptionState(payload.subscriptionState),
      expiryTime: expiry ? Date.parse(expiry) : 0,
      autoRenewing: lineItem?.autoRenewingPlan?.autoRenewEnabled ?? payload.autoRenewing ?? false,
      acknowledged: payload.acknowledgementState === 1,
      raw: payload,
    };
  }

  private async accessToken(): Promise<string> {
    const now = Date.now();
    if (this.cachedToken && this.cachedToken.expiresAt > now + 60_000) {
      return this.cachedToken.value;
    }
    const assertion = createJwtAssertion(this.options.serviceAccount, now);
    const response = await this.fetchImpl(this.tokenUrl, {
      method: 'POST',
      headers: {'content-type': 'application/x-www-form-urlencoded'},
      body: new URLSearchParams({
        grant_type: 'urn:ietf:params:oauth:grant-type:jwt-bearer',
        assertion,
      }).toString(),
      signal: AbortSignal.timeout(this.timeoutMs),
    });
    if (!response.ok) {
      const body = await response.text().catch(() => '');
      throw new Error(`Google OAuth token request failed (${response.status}): ${body.slice(0, 200)}`);
    }
    const payload = (await response.json()) as {access_token?: string; expires_in?: number};
    if (!payload.access_token) throw new Error('Google OAuth returned no access token.');
    this.cachedToken = {
      value: payload.access_token,
      expiresAt: now + (payload.expires_in ?? 3600) * 1000,
    };
    return payload.access_token;
  }
}

export interface Entitlement {
  tier: PlanTier | null;
  locations: number;
  trialActive: boolean;
  expiresAt: number;
  productId: string | null;
}

export function resolveEntitlement(
  subscriptions: VerifiedSubscription[],
  config: BillingConfig,
  trialEndsAt: number,
  at: number = Date.now(),
): Entitlement {
  const active = subscriptions.filter((subscription) => isEntitled(subscription, at));
  const best = active.sort((a, b) => {
    const aPlan = config.plans.find((plan) => plan.productId === a.productId);
    const bPlan = config.plans.find((plan) => plan.productId === b.productId);
    return (bPlan?.locations ?? 0) - (aPlan?.locations ?? 0);
  })[0];
  if (best) {
    const plan = config.plans.find((item) => item.productId === best.productId);
    return {
      tier: plan?.tier ?? 'locations_1',
      locations: plan?.locations ?? 1,
      trialActive: false,
      expiresAt: best.expiryTime,
      productId: best.productId,
    };
  }
  if (trialEndsAt > at) {
    return {
      tier: 'trial',
      locations: 3,
      trialActive: true,
      expiresAt: trialEndsAt,
      productId: null,
    };
  }
  return {tier: null, locations: 0, trialActive: false, expiresAt: 0, productId: null};
}

export function billingConfigFromFirestore(value: unknown): BillingConfig {
  return normalizeBillingConfig(value);
}
