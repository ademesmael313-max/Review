import type {FacebookPage, FacebookRecommendation} from './facebookTypes';

export interface FacebookTokens {
  accessToken: string;
  expiresAt: number;
}

export interface FacebookDebugToken {
  isValid: boolean;
  expiresAt: number;
  userId: string | null;
  scopes: string[];
}

export interface FacebookClient {
  exchangeCode(code: string): Promise<FacebookTokens>;
  extendUserToken(token: string): Promise<FacebookTokens>;
  debugToken(token: string): Promise<FacebookDebugToken>;
  listPages(userToken: string): Promise<FacebookPage[]>;
  listRecommendations(pageToken: string, pageId: string, cursor?: string): Promise<{items: FacebookRecommendation[]; next: string | null}>;
  revokePermissions(userToken: string, userId: string): Promise<void>;
}

export interface FacebookClientOptions {
  baseUrl: string;
  appId: string;
  appSecret: string;
  redirectUri: string;
  apiVersion: string;
  timeoutMs?: number;
  fetchImpl?: typeof fetch;
}

export class FacebookApiError extends Error {
  readonly status: number;
  readonly code: number | null;

  constructor(message: string, status: number, code: number | null = null) {
    super(message);
    this.name = 'FacebookApiError';
    this.status = status;
    this.code = code;
  }
}

function graphError(payload: unknown, status: number): FacebookApiError {
  const error = (payload as {error?: {message?: string; code?: number}} | null)?.error;
  return new FacebookApiError(
    `Facebook Graph returned ${status}${error?.code ? ` (code ${error.code})` : ''}: ${error?.message ?? 'unknown error'}`,
    status,
    error?.code ?? null,
  );
}

export function createFacebookClient(options: FacebookClientOptions): FacebookClient {
  const fetchImpl = options.fetchImpl ?? fetch;
  const baseUrl = options.baseUrl.replace(/\/$/, '');
  const version = options.apiVersion.replace(/^v/i, 'v');
  const timeoutMs = options.timeoutMs ?? 15_000;

  const getJson = async (path: string, params: Record<string, string | undefined>): Promise<unknown> => {
    const url = new URL(`${baseUrl}/${version}${path}`);
    for (const [key, value] of Object.entries(params)) {
      if (value !== undefined) url.searchParams.set(key, value);
    }
    let response: Response;
    try {
      response = await fetchImpl(url.toString(), {signal: AbortSignal.timeout(timeoutMs)});
    } catch (error) {
      throw new FacebookApiError(
        `Facebook request failed: ${(error as Error).message}`,
        0,
      );
    }
    const payload = (await response.json().catch(() => null)) as unknown;
    if (!response.ok) throw graphError(payload, response.status);
    return payload;
  };

  return {
    async exchangeCode(code: string): Promise<FacebookTokens> {
      const payload = (await getJson('/oauth/access_token', {
        client_id: options.appId,
        client_secret: options.appSecret,
        redirect_uri: options.redirectUri,
        code,
      })) as {access_token?: string; expires_in?: number};
      if (!payload.access_token) throw new FacebookApiError('Facebook returned no access token.', 502);
      return {accessToken: payload.access_token, expiresAt: Date.now() + (payload.expires_in ?? 3600) * 1000};
    },

    async extendUserToken(token: string): Promise<FacebookTokens> {
      const payload = (await getJson('/oauth/access_token', {
        grant_type: 'fb_exchange_token',
        client_id: options.appId,
        client_secret: options.appSecret,
        fb_exchange_token: token,
      })) as {access_token?: string; expires_in?: number};
      if (!payload.access_token) throw new FacebookApiError('Facebook returned no long-lived token.', 502);
      return {accessToken: payload.access_token, expiresAt: Date.now() + (payload.expires_in ?? 5184000) * 1000};
    },

    async debugToken(token: string): Promise<FacebookDebugToken> {
      const payload = (await getJson('/debug_token', {
        input_token: token,
        access_token: `${options.appId}|${options.appSecret}`,
      })) as {data?: {is_valid?: boolean; expires_at?: number; user_id?: string; scopes?: string[]}};
      const data = payload.data ?? {};
      return {
        isValid: Boolean(data.is_valid),
        expiresAt: data.expires_at ? data.expires_at * 1000 : 0,
        userId: data.user_id ?? null,
        scopes: data.scopes ?? [],
      };
    },

    async listPages(userToken: string): Promise<FacebookPage[]> {
      const payload = (await getJson('/me/accounts', {
        access_token: userToken,
        fields: 'id,name,category,tasks,access_token',
      })) as {data?: Array<{id: string; name: string; category?: string; tasks?: string[]; access_token?: string}>};
      return (payload.data ?? []).map((page) => ({
        id: page.id,
        name: page.name,
        category: page.category ?? null,
        accessToken: page.access_token ?? '',
        tasks: page.tasks ?? [],
      }));
    },

    async listRecommendations(
      pageToken: string,
      pageId: string,
      cursor?: string,
    ): Promise<{items: FacebookRecommendation[]; next: string | null}> {
      const payload = (await getJson(`/${pageId}/ratings`, {
        access_token: pageToken,
        fields: 'recommendation_type,reviewer{name},review_text,created_time,has_rating,rating',
        limit: '50',
        after: cursor,
      })) as {
        data?: Array<{
          id: string;
          recommendation_type?: string;
          review_text?: string;
          created_time?: string;
          has_rating?: boolean;
          rating?: number;
          reviewer?: {name?: string};
        }>;
        paging?: {cursors?: {after?: string}; next?: string};
      };
      const items: FacebookRecommendation[] = (payload.data ?? []).map((item) => ({
        id: item.id,
        pageId,
        reviewerName: item.reviewer?.name ?? null,
        hasRating: Boolean(item.has_rating),
        rating: typeof item.rating === 'number' ? item.rating : null,
        recommendationType:
          item.recommendation_type === 'negative' ? 'negative' : item.recommendation_type === 'positive' ? 'positive' : null,
        reviewText: item.review_text ?? null,
        createdTime: item.created_time ? Date.parse(item.created_time) : null,
      }));
      const next = payload.paging?.next ? (payload.paging?.cursors?.after ?? 'next') : null;
      return {items, next};
    },

    async revokePermissions(userToken: string, userId: string): Promise<void> {
      const url = new URL(`${baseUrl}/${version}/${userId}/permissions`);
      url.searchParams.set('access_token', userToken);
      await fetchImpl(url.toString(), {method: 'DELETE', signal: AbortSignal.timeout(timeoutMs)});
    },
  };
}

export function facebookConfigFromEnv() {
  return {
    appId: process.env.FACEBOOK_APP_ID ?? '',
    appSecret: process.env.FACEBOOK_APP_SECRET ?? '',
    redirectUri: process.env.FACEBOOK_REDIRECT_URI ?? '',
    apiBaseUrl: process.env.FACEBOOK_API_BASE_URL ?? 'https://graph.facebook.com',
    apiVersion: process.env.FACEBOOK_API_VERSION ?? 'v26.0',
    readEnabled: process.env.FACEBOOK_READ_ENABLED === 'true',
  };
}

export type FacebookConfig = ReturnType<typeof facebookConfigFromEnv>;
