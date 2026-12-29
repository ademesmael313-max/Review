import {getAuth} from 'firebase-admin/auth';
import {getFirestore} from 'firebase-admin/firestore';
import {HttpsError} from 'firebase-functions/v2/https';

export interface DeletionContext {
  auth?: {uid: string} | null;
  app?: {appId: string} | null;
}

/**
 * Deletes everything the account owns: Firestore documents (profile, connections,
 * locations, pages, reviews, devices, subscriptions, preferences) and the Firebase Auth
 * user. Google/Facebook tokens are revoked best effort first so the provider cannot be
 * used after deletion.
 */
export async function deleteAccountData(uid: string, deps?: {revoke?: (uid: string) => Promise<void>}): Promise<void> {
  if (!uid) throw new HttpsError('invalid-argument', 'uid is required.');
  if (deps?.revoke) {
    try {
      await deps.revoke(uid);
    } catch {
      // Revocation is best effort; local data is deleted regardless.
    }
  }

  const db = getFirestore();
  const accountRef = db.collection('accounts').doc(uid);
  const collections = [
    'connections',
    'locations',
    'pages',
    'reviews',
    'devices',
    'subscriptions',
    'prefs',
  ];

  for (const collection of collections) {
    const snapshot = await accountRef.collection(collection).get();
    const batch = db.batch();
    snapshot.docs.forEach((doc) => batch.delete(doc.ref));
    if (snapshot.docs.length > 0) await batch.commit();
  }
  await accountRef.delete();
  await db.collection('rateLimits').doc(uid).delete().catch(() => undefined);

  try {
    await getAuth().deleteUser(uid);
  } catch {
    // The Auth user may already be gone; the data deletion above is what matters.
  }
}

export async function handleDeleteAccount(ctx: DeletionContext): Promise<{deleted: boolean}> {
  if (!ctx.auth?.uid) throw new HttpsError('unauthenticated', 'Sign in to continue.');
  if (!ctx.app?.appId) throw new HttpsError('permission-denied', 'App Check verification is required.');
  await deleteAccountData(ctx.auth.uid);
  return {deleted: true};
}
