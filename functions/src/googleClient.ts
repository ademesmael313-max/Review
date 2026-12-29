/**
 * Google Business Profile client.
 *
 * Every URL is configurable so the same code path can run against a mock server in tests
 * and against `https://businessprofileperformance.googleapis.com`-style hosts in production.
 * The API shape follows the Business Profile API v4:
 *   GET    /v4/accounts
 *   GET    /v4/accounts/{account}/locations
 *   GET    /v4/{location}/reviews?pageSize=&pageToken=
 *   PUT    /v4/{review}/reply        (create or update)
 *   DELETE /v4/{review}/reply
 */

export interface GoogleTokens {
  accessToken: string;
  refreshToken: string | null;
  expiresAt: number;
  scope: string;
  tokenType: string;
}

export interface GoogleAccount {
  name: string;
  accountName: string;
}

export interface GoogleLocation {
  name: string;
  title: string;
  address: string | null;
  metadata: { hasGoogleReview?: boolean } | null;
}

export interface GoogleReview {
  name: string;
  reviewId: string;
  comment: string;
  starRating: string | null;
  reviewer: { displayName: string | null } | null;
  createTime: string | null;
  updateTime: string | null;
  reviewReply: { comment: string; updateTime: string | null } | null;
}

export interface Page<T> {
  items: T[];
  nextPageToken: string | null;
}

export interface GoogleBusinessClient {
  refreshAccessToken(refreshToken: string): Promise<GoogleTokens>;
  listAccounts(): Promise<Page<GoogleAccount>>;
  listLocations(account: string, pageToken?: string): Promise<Page<GoogleLocation>>;
  listReviews(location: string, pageToken?: string): Promise<Page<GoogleReview>>;
  createReply(reviewName: string, comment: string): Promise<{ comment: string }>;
  updateReply(reviewName: string, comment: string): Promise<{ comment: string }>;
  deleteReply(reviewName: string): Promise<void>;
  setNotificationSetting(account: string, pubsubTopic: string): Promise<void>;
  revokeToken(token: string): Promise<void>;
}

export interface GoogleClientOptions {
  baseUrl: string;
  tokenUrl: string;
  accessToken: string;
  clientId?: string;
  clientSecret?: string;
  timeoutMs?: number;
  fetchImpl?: typeof fetch;
}

export class GoogleApiError extends Error {
  readonly status: number;

  constructor(message: string, status: number) {
    super(message);
    this.name = 'GoogleApiError';
    this.status = status;
  }
}

export function starRatingToNumber(starRating: string | null | undefined): number | null {
  if (!starRating) return null;
  const match = /^FIVE$|^FOUR$|^THREE$|^TWO$|^ONE$/.exec(starRating);
  if (match) {
    return {ONE: 1, TWO: 2, THREE: 3, FOUR: 4, FIVE: 5}[starRating as 'ONE' | 'TWO' | 'THREE' | 'FOUR' | 'FIVE'] ?? null;
  }
  const numeric = Number(starRating);
  return Number.isFinite(numeric) && numeric >= 1 && numeric <= 5 ? Math.round(numeric) : null;
}

export function createGoogleBusinessClient(options: GoogleClientOptions): GoogleBusinessClient {
  const fetchImpl = options.fetchImpl ?? fetch;
  const baseUrl = options.baseUrl.replace(/\/$/, '');
  const timeoutMs = options.timeoutMs ?? 15_000;

  const request = async <T>(path: string, init: RequestInit = {}): Promise<T> => {
    let response: Response;
    try {
      response = await fetchImpl(`${baseUrl}${path}`, {
        ...init,
        headers: {
          authorization: `Bearer ${options.accessToken}`,
          'content-type': 'application/json',
          ...(init.headers ?? {}),
        },
        signal: AbortSignal.timeout(timeoutMs),
      });
    } catch (error) {
      throw new GoogleApiError(
        error instanceof Error && (error.name === 'TimeoutError' || error.name === 'AbortError')
          ? 'Google Business Profile timed out.'
          : `Google Business Profile request failed: ${(error as Error).message}`,
        0,
      );
    }

    if (!response.ok) {
      const body = await response.text().catch(() => '');
      throw new GoogleApiError(`Google Business Profile returned ${response.status}: ${body.slice(0, 300)}`, response.status);
    }
    if (response.status === 204) return undefined as T;
    return (await response.json()) as T;
  };

  return {
    async refreshAccessToken(refreshToken: string): Promise<GoogleTokens> {
      const body = new URLSearchParams({
        client_id: options.clientId ?? '',
        client_secret: options.clientSecret ?? '',
        refresh_token: refreshToken,
        grant_type: 'refresh_token',
      });
      let response: Response;
      try {
        response = await fetchImpl(options.tokenUrl, {
          method: 'POST',
          headers: {'content-type': 'application/x-www-form-urlencoded'},
          body: body.toString(),
          signal: AbortSignal.timeout(timeoutMs),
        });
      } catch (error) {
        throw new GoogleApiError(
          `Google token refresh failed: ${(error as Error).message}`,
          0,
        );
      }
      if (!response.ok) {
        const text = await response.text().catch(() => '');
        throw new GoogleApiError(`Google token refresh returned ${response.status}: ${text.slice(0, 300)}`, response.status);
      }
      const payload = (await response.json()) as {
        access_token?: string;
        refresh_token?: string;
        expires_in?: number;
        scope?: string;
        token_type?: string;
      };
      if (!payload.access_token) {
        throw new GoogleApiError('Google token refresh returned no access token.', 502);
      }
      return {
        accessToken: payload.access_token,
        refreshToken: payload.refresh_token ?? null,
        expiresAt: Date.now() + (payload.expires_in ?? 3600) * 1000,
        scope: payload.scope ?? '',
        tokenType: payload.token_type ?? 'Bearer',
      };
    },

    async listAccounts(): Promise<Page<GoogleAccount>> {
      const payload = await request<{ accounts?: GoogleAccount[] }>('/v4/accounts');
      return {items: payload.accounts ?? [], nextPageToken: null};
    },

    async listLocations(account: string, pageToken?: string): Promise<Page<GoogleLocation>> {
      const query = new URLSearchParams();
      if (pageToken) query.set('pageToken', pageToken);
      // The API takes the numeric account id, not the `accounts/{id}` resource name.
      const accountId = account.split('/').filter(Boolean).pop() ?? account;
      const payload = await request<{ locations?: GoogleLocation[]; nextPageToken?: string }>(
        `/v4/accounts/${encodeURIComponent(accountId)}/locations${query.toString() ? `?${query}` : ''}`,
      );
      return {items: payload.locations ?? [], nextPageToken: payload.nextPageToken ?? null};
    },

    async listReviews(location: string, pageToken?: string): Promise<Page<GoogleReview>> {
      const query = new URLSearchParams({pageSize: '50'});
      if (pageToken) query.set('pageToken', pageToken);
      const payload = await request<{ reviews?: GoogleReview[]; nextPageToken?: string }>(
        `/v4/${encodeURIComponent(location)}/reviews?${query.toString()}`,
      );
      return {items: payload.reviews ?? [], nextPageToken: payload.nextPageToken ?? null};
    },

    async createReply(reviewName: string, comment: string): Promise<{ comment: string }> {
      const payload = await request<{ reply?: { comment: string } }>(
        `/v4/${encodeURIComponent(reviewName)}/reply`,
        {method: 'PUT', body: JSON.stringify({reply: {comment}})},
      );
      return {comment: payload.reply?.comment ?? comment};
    },

    async updateReply(reviewName: string, comment: string): Promise<{ comment: string }> {
      const payload = await request<{ reply?: { comment: string } }>(
        `/v4/${encodeURIComponent(reviewName)}/reply`,
        {method: 'PUT', body: JSON.stringify({reply: {comment}})},
      );
      return {comment: payload.reply?.comment ?? comment};
    },

    async deleteReply(reviewName: string): Promise<void> {
      await request<void>(`/v4/${encodeURIComponent(reviewName)}/reply`, {method: 'DELETE'});
    },

    async setNotificationSetting(account: string, pubsubTopic: string): Promise<void> {
      await request<void>(`/v4/${encodeURIComponent(account)}`, {
        method: 'PATCH',
        body: JSON.stringify({notificationSetting: {pubsubTopic}}),
      });
    },

    async revokeToken(token: string): Promise<void> {
      await fetchImpl(`https://oauth2.googleapis.com/revoke?token=${encodeURIComponent(token)}`, {
        method: 'POST',
        headers: {'content-type': 'application/x-www-form-urlencoded'},
        signal: AbortSignal.timeout(timeoutMs),
      });
    },
  };
}
