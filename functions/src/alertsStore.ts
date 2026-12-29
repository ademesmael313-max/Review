import {FieldValue, getFirestore} from 'firebase-admin/firestore';
import type {BillingConfig, VerifiedSubscription} from './billing';
import type {NotificationPrefs} from './notifications';
import type {ReviewRecord} from './accountTypes';

export interface StoredSubscription {
  purchaseToken: string;
  productId: string;
  state: string;
  expiryTime: number;
  autoRenewing: boolean;
  orderId: string | null;
  verifiedAt: number;
}

export interface AccountSummary {
  uid: string;
  displayName: string | null;
  email: string | null;
  createdAt: number;
}

export interface AlertsStore {
  listAccountUids(): Promise<string[]>;
  getAccountSummary(uid: string): Promise<AccountSummary | null>;
  getNotificationPrefs(uid: string): Promise<NotificationPrefs | null>;
  saveNotificationPrefs(uid: string, prefs: NotificationPrefs): Promise<void>;

  saveDeviceToken(uid: string, token: string, platform: string): Promise<void>;
  listDeviceTokens(uid: string): Promise<string[]>;
  removeDeviceToken(uid: string, token: string): Promise<void>;

  getBillingConfig(): Promise<BillingConfig | null>;
  saveSubscription(uid: string, subscription: StoredSubscription): Promise<void>;
  listSubscriptions(uid: string): Promise<StoredSubscription[]>;
  getTrialEndsAt(uid: string): Promise<number>;

  listReviews(uid: string): Promise<ReviewRecord[]>;
  getReview(uid: string, reviewId: string): Promise<ReviewRecord | null>;
}

/**
 * Firestore layout:
 *   accounts/{uid}                       displayName, email, createdAt, trialEndsAt
 *   accounts/{uid}/prefs/notifications   quiet hours + digest switches
 *   accounts/{uid}/devices/{tokenHash}   FCM registration tokens
 *   accounts/{uid}/subscriptions/{token} verified Play purchases
 *   billing/config                       product ids, tiers, trial length (store config)
 */
export class FirestoreAlertsStore implements AlertsStore {
  private db = getFirestore();

  private accountRef(uid: string) {
    return this.db.collection('accounts').doc(uid);
  }

  async listAccountUids(): Promise<string[]> {
    const snapshot = await this.db.collection('accounts').get();
    return snapshot.docs.map((doc) => doc.id);
  }

  async getAccountSummary(uid: string): Promise<AccountSummary | null> {
    const snapshot = await this.accountRef(uid).get();
    if (!snapshot.exists) return null;
    const data = snapshot.data() ?? {};
    return {
      uid,
      displayName: (data.displayName as string | null) ?? null,
      email: (data.email as string | null) ?? null,
      createdAt: Number(data.createdAt ?? 0),
    };
  }

  async getNotificationPrefs(uid: string): Promise<NotificationPrefs | null> {
    const snapshot = await this.accountRef(uid).collection('prefs').doc('notifications').get();
    if (!snapshot.exists) return null;
    return snapshot.data() as NotificationPrefs;
  }

  async saveNotificationPrefs(uid: string, prefs: NotificationPrefs): Promise<void> {
    await this.accountRef(uid).collection('prefs').doc('notifications').set(prefs);
  }

  async saveDeviceToken(uid: string, token: string, platform: string): Promise<void> {
    await this.accountRef(uid).collection('devices').doc(token).set({
      platform,
      updatedAt: FieldValue.serverTimestamp(),
    });
  }

  async listDeviceTokens(uid: string): Promise<string[]> {
    const snapshot = await this.accountRef(uid).collection('devices').get();
    return snapshot.docs.map((doc) => doc.id);
  }

  async removeDeviceToken(uid: string, token: string): Promise<void> {
    await this.accountRef(uid).collection('devices').doc(token).delete();
  }

  async getBillingConfig(): Promise<BillingConfig | null> {
    const snapshot = await this.db.collection('billing').doc('config').get();
    return snapshot.exists ? (snapshot.data() as BillingConfig) : null;
  }

  async saveSubscription(uid: string, subscription: StoredSubscription): Promise<void> {
    await this.accountRef(uid).collection('subscriptions').doc(subscription.purchaseToken).set(subscription);
  }

  async listSubscriptions(uid: string): Promise<StoredSubscription[]> {
    const snapshot = await this.accountRef(uid).collection('subscriptions').get();
    return snapshot.docs.map((doc) => doc.data() as StoredSubscription);
  }

  async getTrialEndsAt(uid: string): Promise<number> {
    const snapshot = await this.accountRef(uid).get();
    const data = snapshot.data() ?? {};
    if (typeof data.trialEndsAt === 'number') return data.trialEndsAt;
    return 0;
  }

  async listReviews(uid: string): Promise<ReviewRecord[]> {
    const snapshot = await this.accountRef(uid).collection('reviews').get();
    return snapshot.docs.map((doc) => ({
      ...(doc.data() as Omit<ReviewRecord, 'id'>),
      id: doc.id,
      platform: (doc.data() as Partial<ReviewRecord>).platform ?? 'google',
      recommendation: (doc.data() as Partial<ReviewRecord>).recommendation ?? null,
    }));
  }

  async getReview(uid: string, reviewId: string): Promise<ReviewRecord | null> {
    const snapshot = await this.accountRef(uid).collection('reviews').doc(reviewId).get();
    if (!snapshot.exists) return null;
    const data = snapshot.data() as Omit<ReviewRecord, 'id'>;
    return {
      ...data,
      id: snapshot.id,
      platform: data.platform ?? 'google',
      recommendation: data.recommendation ?? null,
    };
  }
}

export function toStoredSubscription(subscription: VerifiedSubscription): StoredSubscription {
  return {
    purchaseToken: subscription.purchaseToken,
    productId: subscription.productId,
    state: subscription.state,
    expiryTime: subscription.expiryTime,
    autoRenewing: subscription.autoRenewing,
    orderId: subscription.orderId,
    verifiedAt: Date.now(),
  };
}
