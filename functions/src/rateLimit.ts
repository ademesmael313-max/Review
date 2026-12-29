import {FieldValue, getFirestore} from 'firebase-admin/firestore';
import {HttpsError} from 'firebase-functions/v2/https';
import type {RateLimiter} from './types';

export const MINUTE_LIMIT = 10;
export const DAY_LIMIT = 60;

/**
 * Per-account rate limit stored in Firestore. Limits are deliberately conservative for a
 * paid AI call; adjust via the constants when product limits change.
 */
export class FirestoreRateLimiter implements RateLimiter {
  async consume(uid: string): Promise<void> {
    const db = getFirestore();
    const ref = db.collection('rateLimits').doc(uid);
    const now = Date.now();
    const minuteWindow = Math.floor(now / 60_000);
    const dayKey = new Date(now).toISOString().slice(0, 10);

    await db.runTransaction(async (transaction) => {
      const snapshot = await transaction.get(ref);
      const data = snapshot.data() ?? {};
      const minuteCount = data.minuteWindow === minuteWindow ? Number(data.minuteCount ?? 0) : 0;
      const dayCount = data.dayKey === dayKey ? Number(data.dayCount ?? 0) : 0;

      if (minuteCount >= MINUTE_LIMIT) {
        throw new HttpsError('resource-exhausted', 'Too many draft requests. Please wait a minute and try again.');
      }
      if (dayCount >= DAY_LIMIT) {
        throw new HttpsError('resource-exhausted', 'Daily draft limit reached. Please try again tomorrow.');
      }

      transaction.set(
        ref,
        {
          minuteWindow,
          minuteCount: minuteCount + 1,
          dayKey,
          dayCount: dayCount + 1,
          updatedAt: FieldValue.serverTimestamp(),
        },
        {merge: true},
      );
    });
  }
}
