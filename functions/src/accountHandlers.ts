import {HttpsError} from 'firebase-functions/v2/https';
import type {AccountDeps} from './accountDeps';
import type {LocationRecord} from './accountTypes';
import {listGoogleLocations, setSelectedLocations} from './locations';

export interface AccountContext {
  auth?: {uid: string} | null;
  app?: {appId: string} | null;
}

export function requireAccount(ctx: AccountContext): string {
  if (!ctx.auth?.uid) {
    throw new HttpsError('unauthenticated', 'Sign in to continue.');
  }
  if (!ctx.app?.appId) {
    throw new HttpsError('permission-denied', 'App Check verification is required.');
  }
  return ctx.auth.uid;
}

export async function listGoogleLocationsForAccount(
  deps: AccountDeps,
  ctx: AccountContext,
): Promise<{locations: LocationRecord[]}> {
  const uid = requireAccount(ctx);
  const locations = await listGoogleLocations(deps, uid);
  return {locations};
}

export {setSelectedLocations};

export interface AccountStatus {
  connected: boolean;
  email: string | null;
  connectedAt: number;
  locations: LocationRecord[];
  replies: Array<{
    reviewId: string;
    status: string;
    reason: string | null;
    replyComment: string | null;
    errorMessage: string | null;
  }>;
}

/** Single round-trip for the Accounts screen: connection, locations and reply states. */
export async function getAccountStatus(deps: AccountDeps, ctx: AccountContext): Promise<AccountStatus> {
  const uid = requireAccount(ctx);
  const [account, connection, locations, reviews] = await Promise.all([
    deps.store.getAccount(uid),
    deps.store.getConnection(uid),
    deps.store.listLocations(uid),
    deps.store.listReviews(uid),
  ]);

  return {
    connected: connection !== null,
    email: account?.email ?? null,
    connectedAt: connection?.connectedAt ?? 0,
    locations,
    replies: reviews
      .filter((review) => review.replyComment !== null || review.rejectionReason !== null)
      .map((review) => ({
        reviewId: review.id,
        status: review.replyStatus,
        reason: review.rejectionReason,
        replyComment: review.replyComment,
        errorMessage: review.errorMessage,
      })),
  };
}
