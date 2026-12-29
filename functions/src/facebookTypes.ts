/**
 * Facebook capability states mirror the Phase 0 feasibility review
 * (`docs/feasibility.md`): Recommendation reading is unavailable for Graph v22+ (error 12)
 * and no recommendation reply operation is documented. Nothing here may claim otherwise.
 */
export const CAPABILITIES = ['confirmed', 'needs-approval', 'unavailable'] as const;
export type CapabilityState = (typeof CAPABILITIES)[number];

export const FACEBOOK_READ_CAPABILITY: CapabilityState = 'unavailable';
export const FACEBOOK_REPLY_CAPABILITY: CapabilityState = 'unavailable';

export const FACEBOOK_READ_REASON =
  'Meta deprecated Recommendation fields for Graph v22.0 and later (error 12). Phase 0 did not run a real-Page test, so reading stays off until one succeeds.';
export const FACEBOOK_REPLY_REASON =
  'No Graph recommendation reply operation is documented. Use “Copy and open in Facebook” instead.';

/** Permissions requested at login. Only the ones Phase 0 confirmed. */
export const FACEBOOK_SCOPES = ['pages_show_list', 'pages_read_user_content'];

export interface FacebookPageRecord {
  id: string;
  name: string;
  category: string | null;
  selected: boolean;
  pageTokenEnc: string;
  connectedAt: number;
}

export interface FacebookConnectionRecord {
  userTokenEnc: string;
  expiresAt: number;
  appScopedUserId: string | null;
  scopes: string[];
  connectedAt: number;
}

export interface FacebookPage {
  id: string;
  name: string;
  category: string | null;
  accessToken: string;
  tasks: string[];
}

export interface FacebookRecommendation {
  id: string;
  pageId: string;
  reviewerName: string | null;
  hasRating: boolean;
  rating: number | null;
  recommendationType: 'positive' | 'negative' | null;
  reviewText: string | null;
  createdTime: number | null;
}

export type ManualAction = 'copied' | 'opened';

export interface FacebookSyncResult {
  status: 'synced' | 'unavailable' | 'not-connected';
  synced: number;
  pages: number;
  reason: string | null;
  failures: Array<{pageId: string; reason: string}>;
}
