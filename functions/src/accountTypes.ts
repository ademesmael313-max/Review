import type {FacebookConnectionRecord, FacebookPageRecord} from './facebookTypes';

export const REPLY_STATUSES = ['pending', 'approved', 'rejected'] as const;
export type ReplyStatus = (typeof REPLY_STATUSES)[number];

export interface AccountRecord {
  uid: string;
  email: string | null;
  displayName: string | null;
  createdAt: number;
  updatedAt: number;
  selectedLocationIds: string[];
}

export interface ConnectionRecord {
  accessTokenEnc: string;
  refreshTokenEnc: string;
  expiresAt: number;
  scopes: string[];
  connectedAt: number;
}

export interface LocationRecord {
  id: string;
  locationName: string;
  title: string;
  address: string | null;
  hasGoogleReview: boolean;
  selected: boolean;
}

export type ReviewPlatform = 'google' | 'facebook';

export interface ReviewRecord {
  id: string;
  platform: ReviewPlatform;
  locationId: string;
  locationName: string;
  googleReviewName: string;
  reviewerName: string | null;
  rating: number | null;
  comment: string;
  recommendation: 'positive' | 'negative' | null;
  replyStatus: ReplyStatus;
  replyComment: string | null;
  rejectionReason: string | null;
  errorMessage: string | null;
  sourceCreatedAt: number;
  updatedAt: number;
  /** Set when a push was sent for this review so alerts are never duplicated. */
  alertedAt?: number | null;
  /** Audit trail for the copy-and-open fallback; never claims a reply was posted. */
  manualCopiedAt?: number | null;
  manualOpenedAt?: number | null;
}

export interface OauthStateRecord {
  state: string;
  uid: string;
  expiresAt: number;
  used: boolean;
}

export interface AccountStore {
  getAccount(uid: string): Promise<AccountRecord | null>;
  upsertAccount(account: AccountRecord): Promise<void>;

  getConnection(uid: string): Promise<ConnectionRecord | null>;
  saveConnection(uid: string, connection: ConnectionRecord): Promise<void>;
  deleteConnection(uid: string): Promise<void>;

  listLocations(uid: string): Promise<LocationRecord[]>;
  saveLocation(uid: string, location: LocationRecord): Promise<void>;
  setSelectedLocations(uid: string, locationIds: string[]): Promise<void>;

  listReviews(uid: string): Promise<ReviewRecord[]>;
  getReview(uid: string, reviewId: string): Promise<ReviewRecord | null>;
  saveReview(uid: string, review: ReviewRecord): Promise<void>;

  saveOauthState(state: OauthStateRecord): Promise<void>;
  consumeOauthState(state: string): Promise<OauthStateRecord | null>;

  getFacebookConnection(uid: string): Promise<FacebookConnectionRecord | null>;
  saveFacebookConnection(uid: string, connection: FacebookConnectionRecord): Promise<void>;
  deleteFacebookConnection(uid: string): Promise<void>;

  listFacebookPages(uid: string): Promise<FacebookPageRecord[]>;
  saveFacebookPage(uid: string, page: FacebookPageRecord): Promise<void>;
  setSelectedFacebookPages(uid: string, pageIds: string[]): Promise<void>;
}
