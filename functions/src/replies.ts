import {HttpsError} from 'firebase-functions/v2/https';
import type {AccountDeps} from './accountDeps';
import type {ReplyStatus, ReviewRecord} from './accountTypes';
import {getValidAccessToken} from './connections';
import {moderateReply, MAX_REPLY_LENGTH} from './moderation';

export interface ReplyContext {
  auth?: {uid: string} | null;
  app?: {appId: string} | null;
}

export interface ReplyInput {
  reviewId: string;
  comment: string;
  allowCompensation?: boolean;
  allowPrivateDetails?: boolean;
}

export interface ReplyOutcome {
  reviewId: string;
  status: ReplyStatus;
  reason: string | null;
  replyComment: string | null;
}

function requireAccount(ctx: ReplyContext): string {
  if (!ctx.auth?.uid) {
    throw new HttpsError('unauthenticated', 'Sign in to manage replies.');
  }
  if (!ctx.app?.appId) {
    throw new HttpsError('permission-denied', 'App Check verification is required.');
  }
  return ctx.auth.uid;
}

function validateComment(comment: unknown): string {
  if (typeof comment !== 'string') {
    throw new HttpsError('invalid-argument', 'comment must be a string.');
  }
  const trimmed = comment.trim();
  if (trimmed.length < 2) {
    throw new HttpsError('invalid-argument', 'Write at least a couple of characters.');
  }
  if (trimmed.length > MAX_REPLY_LENGTH) {
    throw new HttpsError('invalid-argument', `Replies are limited to ${MAX_REPLY_LENGTH} characters.`);
  }
  return trimmed;
}

async function loadReview(deps: AccountDeps, uid: string, reviewId: string): Promise<ReviewRecord> {
  if (typeof reviewId !== 'string' || !reviewId.trim()) {
    throw new HttpsError('invalid-argument', 'reviewId is required.');
  }
  const review = await deps.store.getReview(uid, reviewId);
  if (!review) {
    throw new HttpsError('not-found', 'That review is not in this account.');
  }
  return review;
}

async function postToGoogle(
  deps: AccountDeps,
  uid: string,
  review: ReviewRecord,
  comment: string,
  mode: 'create' | 'update',
): Promise<void> {
  const accessToken = await getValidAccessToken(deps, uid);
  const client = deps.createClient(accessToken);
  try {
    if (mode === 'create') {
      await client.createReply(review.googleReviewName, comment);
    } else {
      await client.updateReply(review.googleReviewName, comment);
    }
  } catch (error) {
    const status = (error as {status?: number}).status ?? 0;
    throw new HttpsError(
      'unavailable',
      `Google Business Profile did not accept the reply${
        status ? ` (HTTP ${status})` : ''
      }. It is saved as pending — try again.`,
    );
  }
}

/**
 * Submits a reply: it is stored as `pending`, screened by `moderateReply`, then either
 * rejected with a reason or posted to Google and marked `approved`.
 */
export async function submitReply(
  deps: AccountDeps,
  ctx: ReplyContext,
  input: ReplyInput,
): Promise<ReplyOutcome> {
  const uid = requireAccount(ctx);
  const comment = validateComment(input?.comment);
  const review = await loadReview(deps, uid, input?.reviewId);

  const decision = moderateReply(comment, {
    reviewComment: review.comment,
    allowCompensation: Boolean(input.allowCompensation),
    allowPrivateDetails: Boolean(input.allowPrivateDetails),
  });

  if (decision.decision === 'rejected') {
    await deps.store.saveReview(uid, {
      ...review,
      replyStatus: 'rejected',
      replyComment: comment,
      rejectionReason: decision.reason,
      errorMessage: null,
      updatedAt: Date.now(),
    });
    return {
      reviewId: review.id,
      status: 'rejected',
      reason: decision.reason,
      replyComment: comment,
    };
  }

  await deps.store.saveReview(uid, {
    ...review,
    replyStatus: 'pending',
    replyComment: comment,
    rejectionReason: null,
    errorMessage: null,
    updatedAt: Date.now(),
  });

  const mode = review.replyStatus === 'approved' && review.replyComment ? 'update' : 'create';
  try {
    await postToGoogle(deps, uid, review, comment, mode);
  } catch (error) {
    await deps.store.saveReview(uid, {
      ...review,
      replyStatus: 'pending',
      replyComment: comment,
      rejectionReason: null,
      errorMessage: (error as Error).message,
      updatedAt: Date.now(),
    });
    throw error;
  }

  await deps.store.saveReview(uid, {
    ...review,
    replyStatus: 'approved',
    replyComment: comment,
    rejectionReason: null,
    errorMessage: null,
    updatedAt: Date.now(),
  });
  return {reviewId: review.id, status: 'approved', reason: null, replyComment: comment};
}

/** Edits an existing reply. The same moderation gate runs before the update is sent. */
export async function updateReply(
  deps: AccountDeps,
  ctx: ReplyContext,
  input: ReplyInput,
): Promise<ReplyOutcome> {
  const uid = requireAccount(ctx);
  const comment = validateComment(input?.comment);
  const review = await loadReview(deps, uid, input?.reviewId);

  if (review.replyStatus !== 'approved') {
    throw new HttpsError('failed-precondition', 'Only a posted reply can be edited.');
  }

  const decision = moderateReply(comment, {
    reviewComment: review.comment,
    allowCompensation: Boolean(input.allowCompensation),
    allowPrivateDetails: Boolean(input.allowPrivateDetails),
  });
  if (decision.decision === 'rejected') {
    await deps.store.saveReview(uid, {
      ...review,
      replyStatus: 'rejected',
      rejectionReason: decision.reason,
      errorMessage: null,
      updatedAt: Date.now(),
    });
    return {reviewId: review.id, status: 'rejected', reason: decision.reason, replyComment: review.replyComment};
  }

  await deps.store.saveReview(uid, {
    ...review,
    replyStatus: 'pending',
    replyComment: comment,
    rejectionReason: null,
    errorMessage: null,
    updatedAt: Date.now(),
  });
  try {
    await postToGoogle(deps, uid, review, comment, 'update');
  } catch (error) {
    await deps.store.saveReview(uid, {
      ...review,
      replyStatus: 'pending',
      replyComment: review.replyComment,
      rejectionReason: null,
      errorMessage: (error as Error).message,
      updatedAt: Date.now(),
    });
    throw error;
  }

  await deps.store.saveReview(uid, {
    ...review,
    replyStatus: 'approved',
    replyComment: comment,
    rejectionReason: null,
    errorMessage: null,
    updatedAt: Date.now(),
  });
  return {reviewId: review.id, status: 'approved', reason: null, replyComment: comment};
}

/** Deletes the reply on Google and clears the local state. */
export async function deleteReply(
  deps: AccountDeps,
  ctx: ReplyContext,
  input: {reviewId: string},
): Promise<{reviewId: string; status: ReplyStatus}> {
  const uid = requireAccount(ctx);
  const review = await loadReview(deps, uid, input?.reviewId);

  if (review.replyStatus === 'approved' && review.replyComment) {
    const accessToken = await getValidAccessToken(deps, uid);
    try {
      await deps.createClient(accessToken).deleteReply(review.googleReviewName);
    } catch (error) {
      throw new HttpsError(
        'unavailable',
        `Google Business Profile did not accept the deletion. ${(error as Error).message}`,
      );
    }
  }

  await deps.store.saveReview(uid, {
    ...review,
    replyStatus: 'pending',
    replyComment: null,
    rejectionReason: null,
    errorMessage: null,
    updatedAt: Date.now(),
  });
  return {reviewId: review.id, status: 'pending'};
}

export interface ReplyStateSummary {
  reviewId: string;
  status: ReplyStatus;
  reason: string | null;
  replyComment: string | null;
  errorMessage: string | null;
}

export function summarizeReply(review: ReviewRecord): ReplyStateSummary {
  return {
    reviewId: review.id,
    status: review.replyStatus,
    reason: review.rejectionReason,
    replyComment: review.replyComment,
    errorMessage: review.errorMessage,
  };
}

export async function listReplyStates(deps: AccountDeps, ctx: ReplyContext): Promise<ReplyStateSummary[]> {
  const uid = requireAccount(ctx);
  const reviews = await deps.store.listReviews(uid);
  return reviews
    .filter((review) => review.replyComment !== null || review.rejectionReason !== null)
    .map(summarizeReply);
}
