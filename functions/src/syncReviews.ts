import {HttpsError} from 'firebase-functions/v2/https';
import type {AccountDeps} from './accountDeps';
import type {ReviewRecord} from './accountTypes';
import {getValidAccessToken} from './connections';
import {selectedLocations} from './locations';
import {starRatingToNumber, type GoogleReview} from './googleClient';

export const MAX_PAGES_PER_LOCATION = 5;
export const MAX_REVIEWS_PER_LOCATION = 250;

export interface SyncResult {
  synced: number;
  locations: number;
  pages: number;
  truncated: boolean;
}

export function reviewIdFromName(reviewName: string): string {
  const segments = reviewName.split('/').filter(Boolean);
  return segments[segments.length - 1] ?? reviewName;
}

export function toReviewRecord(
  uid: string,
  locationId: string,
  locationName: string,
  review: GoogleReview,
  existing: ReviewRecord | null,
): ReviewRecord {
  const posted = review.reviewReply?.comment ?? null;
  const replyStatus = posted
    ? 'approved'
    : existing && (existing.replyStatus === 'rejected' || existing.replyStatus === 'pending')
      ? existing.replyStatus
      : 'pending';
  return {
    id: reviewIdFromName(review.name),
    platform: 'google',
    locationId,
    locationName,
    googleReviewName: review.name,
    reviewerName: review.reviewer?.displayName ?? null,
    rating: starRatingToNumber(review.starRating),
    comment: review.comment,
    recommendation: null,
    replyStatus,
    replyComment: posted ?? existing?.replyComment ?? null,
    // A previously rejected reply stays rejected until the owner edits it, so the reason survives.
    rejectionReason: posted ? null : existing?.rejectionReason ?? null,
    errorMessage: posted ? null : existing?.errorMessage ?? null,
    sourceCreatedAt: review.createTime ? Date.parse(review.createTime) : 0,
    updatedAt: Date.now(),
  };
}

/**
 * Pulls reviews page by page for every selected location. Bounded so a single invocation
 * stays inside the function timeout; the owner can sync again to fetch the next pages.
 */
export async function syncReviews(
  deps: AccountDeps,
  uid: string,
  options: {maxPages?: number} = {},
): Promise<SyncResult> {
  const locations = await selectedLocations(deps, uid);
  if (locations.length === 0) {
    throw new HttpsError('failed-precondition', 'Select at least one location before syncing.');
  }

  const accessToken = await getValidAccessToken(deps, uid);
  const client = deps.createClient(accessToken);
  const maxPages = options.maxPages ?? MAX_PAGES_PER_LOCATION;

  let synced = 0;
  let pages = 0;
  let truncated = false;

  for (const location of locations) {
    let pageToken: string | null = null;
    let locationPages = 0;
    do {
      const page = await client.listReviews(location.locationName, pageToken ?? undefined);
      pages += 1;
      locationPages += 1;
      for (const review of page.items) {
        const id = reviewIdFromName(review.name);
        const existing = await deps.store.getReview(uid, id);
        await deps.store.saveReview(
          uid,
          toReviewRecord(uid, location.id, location.locationName, review, existing),
        );
        synced += 1;
      }
      pageToken = page.nextPageToken;
      if (pageToken && (locationPages >= maxPages || synced >= MAX_REVIEWS_PER_LOCATION)) {
        truncated = true;
        break;
      }
    } while (pageToken);
  }

  return {synced, locations: locations.length, pages, truncated};
}
