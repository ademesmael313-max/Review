import {FieldValue, getFirestore} from 'firebase-admin/firestore';
import type {
  AccountRecord,
  AccountStore,
  ConnectionRecord,
  LocationRecord,
  OauthStateRecord,
  ReviewRecord,
} from './accountTypes';
import type {FacebookConnectionRecord, FacebookPageRecord} from './facebookTypes';

/**
 * Firestore layout:
 *   accounts/{uid}                                   owner profile + selected locations
 *   accounts/{uid}/connections/{provider}            encrypted tokens (backend only)
 *   accounts/{uid}/locations/{locationId}            synced Google Business Profile locations
 *   accounts/{uid}/reviews/{reviewId}                synced reviews + reply state
 *   oauthStates/{state}                              single-use CSRF state (backend only)
 */
function normalizeReview(id: string, data: Omit<ReviewRecord, 'id'>): ReviewRecord {
  return {
    ...data,
    id,
    // Documents written before Facebook support existed have no platform field.
    platform: data.platform ?? 'google',
    recommendation: data.recommendation ?? null,
  };
}

export class FirestoreAccountStore implements AccountStore {
  private db = getFirestore();

  private accountRef(uid: string) {
    return this.db.collection('accounts').doc(uid);
  }

  async getAccount(uid: string): Promise<AccountRecord | null> {
    const snapshot = await this.accountRef(uid).get();
    if (!snapshot.exists) return null;
    const data = snapshot.data() ?? {};
    return {
      uid,
      email: (data.email as string | null) ?? null,
      displayName: (data.displayName as string | null) ?? null,
      createdAt: Number(data.createdAt ?? 0),
      updatedAt: Number(data.updatedAt ?? 0),
      selectedLocationIds: (data.selectedLocationIds as string[]) ?? [],
    };
  }

  async upsertAccount(account: AccountRecord): Promise<void> {
    await this.accountRef(account.uid).set(
      {
        email: account.email,
        displayName: account.displayName,
        createdAt: account.createdAt,
        updatedAt: account.updatedAt,
        selectedLocationIds: account.selectedLocationIds,
      },
      {merge: true},
    );
  }

  async getConnection(uid: string): Promise<ConnectionRecord | null> {
    const snapshot = await this.accountRef(uid).collection('connections').doc('google').get();
    if (!snapshot.exists) return null;
    const data = snapshot.data() ?? {};
    return {
      accessTokenEnc: String(data.accessTokenEnc ?? ''),
      refreshTokenEnc: String(data.refreshTokenEnc ?? ''),
      expiresAt: Number(data.expiresAt ?? 0),
      scopes: (data.scopes as string[]) ?? [],
      connectedAt: Number(data.connectedAt ?? 0),
    };
  }

  async saveConnection(uid: string, connection: ConnectionRecord): Promise<void> {
    await this.accountRef(uid).collection('connections').doc('google').set(connection);
  }

  async deleteConnection(uid: string): Promise<void> {
    await this.accountRef(uid).collection('connections').doc('google').delete();
  }

  async listLocations(uid: string): Promise<LocationRecord[]> {
    const snapshot = await this.accountRef(uid).collection('locations').get();
    return snapshot.docs.map((doc) => {
      const data = doc.data();
      return {
        id: doc.id,
        locationName: String(data.locationName ?? ''),
        title: String(data.title ?? ''),
        address: (data.address as string | null) ?? null,
        hasGoogleReview: Boolean(data.hasGoogleReview ?? true),
        selected: Boolean(data.selected ?? false),
      };
    });
  }

  async saveLocation(uid: string, location: LocationRecord): Promise<void> {
    await this.accountRef(uid).collection('locations').doc(location.id).set(location);
  }

  async setSelectedLocations(uid: string, locationIds: string[]): Promise<void> {
    const batch = this.db.batch();
    const snapshot = await this.accountRef(uid).collection('locations').get();
    snapshot.docs.forEach((doc) => {
      batch.update(doc.ref, {selected: locationIds.includes(doc.id)});
    });
    batch.set(
      this.accountRef(uid),
      {selectedLocationIds: locationIds, updatedAt: FieldValue.serverTimestamp()},
      {merge: true},
    );
    await batch.commit();
  }

  async listReviews(uid: string): Promise<ReviewRecord[]> {
    const snapshot = await this.accountRef(uid).collection('reviews').get();
    return snapshot.docs.map((doc) => normalizeReview(doc.id, doc.data() as Omit<ReviewRecord, 'id'>));
  }

  async getReview(uid: string, reviewId: string): Promise<ReviewRecord | null> {
    const snapshot = await this.accountRef(uid).collection('reviews').doc(reviewId).get();
    if (!snapshot.exists) return null;
    return normalizeReview(snapshot.id, snapshot.data() as Omit<ReviewRecord, 'id'>);
  }

  async saveReview(uid: string, review: ReviewRecord): Promise<void> {
    await this.accountRef(uid).collection('reviews').doc(review.id).set(review);
  }

  async getFacebookConnection(uid: string): Promise<FacebookConnectionRecord | null> {
    const snapshot = await this.accountRef(uid).collection('connections').doc('facebook').get();
    if (!snapshot.exists) return null;
    const data = snapshot.data() ?? {};
    return {
      userTokenEnc: String(data.userTokenEnc ?? ''),
      expiresAt: Number(data.expiresAt ?? 0),
      appScopedUserId: (data.appScopedUserId as string | null) ?? null,
      scopes: (data.scopes as string[]) ?? [],
      connectedAt: Number(data.connectedAt ?? 0),
    };
  }

  async saveFacebookConnection(uid: string, connection: FacebookConnectionRecord): Promise<void> {
    await this.accountRef(uid).collection('connections').doc('facebook').set(connection);
  }

  async deleteFacebookConnection(uid: string): Promise<void> {
    await this.accountRef(uid).collection('connections').doc('facebook').delete();
  }

  async listFacebookPages(uid: string): Promise<FacebookPageRecord[]> {
    const snapshot = await this.accountRef(uid).collection('pages').get();
    return snapshot.docs.map((doc) => {
      const data = doc.data();
      return {
        id: doc.id,
        name: String(data.name ?? ''),
        category: (data.category as string | null) ?? null,
        selected: Boolean(data.selected ?? false),
        pageTokenEnc: String(data.pageTokenEnc ?? ''),
        connectedAt: Number(data.connectedAt ?? 0),
      };
    });
  }

  async saveFacebookPage(uid: string, page: FacebookPageRecord): Promise<void> {
    await this.accountRef(uid).collection('pages').doc(page.id).set(page);
  }

  async setSelectedFacebookPages(uid: string, pageIds: string[]): Promise<void> {
    const batch = this.db.batch();
    const snapshot = await this.accountRef(uid).collection('pages').get();
    snapshot.docs.forEach((doc) => {
      batch.update(doc.ref, {selected: pageIds.includes(doc.id)});
    });
    await batch.commit();
  }

  async saveOauthState(state: OauthStateRecord): Promise<void> {
    await this.db.collection('oauthStates').doc(state.state).set(state);
  }

  async consumeOauthState(state: string): Promise<OauthStateRecord | null> {
    const ref = this.db.collection('oauthStates').doc(state);
    return this.db.runTransaction(async (transaction) => {
      const snapshot = await transaction.get(ref);
      if (!snapshot.exists) return null;
      const data = snapshot.data() as OauthStateRecord;
      if (data.used || data.expiresAt < Date.now()) {
        transaction.delete(ref);
        return null;
      }
      transaction.update(ref, {used: true});
      return data;
    });
  }
}
