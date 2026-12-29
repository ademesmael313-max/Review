import {createServer, type IncomingMessage, type ServerResponse, type Server} from 'node:http';
import type {AddressInfo} from 'node:net';
import type {
  AccountRecord,
  AccountStore,
  ConnectionRecord,
  LocationRecord,
  OauthStateRecord,
  ReviewRecord,
} from '../src/accountTypes';

export class InMemoryAccountStore implements AccountStore {
  accounts = new Map<string, AccountRecord>();
  connections = new Map<string, ConnectionRecord>();
  locations = new Map<string, Map<string, LocationRecord>>();
  reviews = new Map<string, Map<string, ReviewRecord>>();
  oauthStates = new Map<string, OauthStateRecord>();
  facebookConnections = new Map<string, import('../src/facebookTypes').FacebookConnectionRecord>();
  facebookPages = new Map<string, Map<string, import('../src/facebookTypes').FacebookPageRecord>>();

  async getAccount(uid: string): Promise<AccountRecord | null> {
    return this.accounts.get(uid) ?? null;
  }

  async upsertAccount(account: AccountRecord): Promise<void> {
    this.accounts.set(account.uid, account);
  }

  async getConnection(uid: string): Promise<ConnectionRecord | null> {
    return this.connections.get(uid) ?? null;
  }

  async saveConnection(uid: string, connection: ConnectionRecord): Promise<void> {
    this.connections.set(uid, connection);
  }

  async deleteConnection(uid: string): Promise<void> {
    this.connections.delete(uid);
  }

  async listLocations(uid: string): Promise<LocationRecord[]> {
    return [...(this.locations.get(uid)?.values() ?? [])];
  }

  async saveLocation(uid: string, location: LocationRecord): Promise<void> {
    const map = this.locations.get(uid) ?? new Map<string, LocationRecord>();
    map.set(location.id, location);
    this.locations.set(uid, map);
  }

  async setSelectedLocations(uid: string, locationIds: string[]): Promise<void> {
    const map = this.locations.get(uid);
    if (map) {
      for (const [id, location] of map) {
        map.set(id, {...location, selected: locationIds.includes(id)});
      }
    }
    const account = this.accounts.get(uid);
    if (account) {
      this.accounts.set(uid, {...account, selectedLocationIds: locationIds});
    }
  }

  async listReviews(uid: string): Promise<ReviewRecord[]> {
    return [...(this.reviews.get(uid)?.values() ?? [])];
  }

  async getReview(uid: string, reviewId: string): Promise<ReviewRecord | null> {
    return this.reviews.get(uid)?.get(reviewId) ?? null;
  }

  async saveReview(uid: string, review: ReviewRecord): Promise<void> {
    const map = this.reviews.get(uid) ?? new Map<string, ReviewRecord>();
    map.set(review.id, review);
    this.reviews.set(uid, map);
  }

  async getFacebookConnection(uid: string) {
    return this.facebookConnections.get(uid) ?? null;
  }

  async saveFacebookConnection(uid: string, connection: import('../src/facebookTypes').FacebookConnectionRecord): Promise<void> {
    this.facebookConnections.set(uid, connection);
  }

  async deleteFacebookConnection(uid: string): Promise<void> {
    this.facebookConnections.delete(uid);
  }

  async listFacebookPages(uid: string) {
    return [...(this.facebookPages.get(uid)?.values() ?? [])];
  }

  async saveFacebookPage(uid: string, page: import('../src/facebookTypes').FacebookPageRecord): Promise<void> {
    const map = this.facebookPages.get(uid) ?? new Map<string, import('../src/facebookTypes').FacebookPageRecord>();
    map.set(page.id, page);
    this.facebookPages.set(uid, map);
  }

  async setSelectedFacebookPages(uid: string, pageIds: string[]): Promise<void> {
    const map = this.facebookPages.get(uid);
    if (!map) return;
    for (const [id, page] of map) {
      map.set(id, {...page, selected: pageIds.includes(id)});
    }
  }

  async saveOauthState(state: OauthStateRecord): Promise<void> {
    this.oauthStates.set(state.state, state);
  }

  async consumeOauthState(state: string): Promise<OauthStateRecord | null> {
    const record = this.oauthStates.get(state);
    if (!record) return null;
    this.oauthStates.delete(state);
    if (record.used || record.expiresAt < Date.now()) return null;
    return record;
  }
}

export interface MockGoogleState {
  accounts: Array<{name: string; accountName: string}>;
  locations: Array<{name: string; title: string; address: string | null; metadata: {hasGoogleReview: boolean}}>;
  reviews: Array<{
    name: string;
    reviewId: string;
    comment: string;
    starRating: string;
    reviewer: {displayName: string};
    createTime: string;
    reviewReply: {comment: string; updateTime: string} | null;
  }>;
  replyCalls: Array<{method: string; reviewName: string; comment?: string}>;
  tokenRequests: number;
  failNextReply?: number;
}

export interface MockGoogleServer {
  baseUrl: string;
  tokenUrl: string;
  state: MockGoogleState;
  close: () => Promise<void>;
}

function json(response: ServerResponse, status: number, body: unknown): void {
  const text = JSON.stringify(body);
  response.writeHead(status, {'content-type': 'application/json'});
  response.end(text);
}

async function readBody(request: IncomingMessage): Promise<string> {
  const chunks: Buffer[] = [];
  for await (const chunk of request) chunks.push(Buffer.from(chunk));
  return Buffer.concat(chunks).toString('utf8');
}

/**
 * Minimal stand-in for the Google Business Profile API and OAuth token endpoint.
 * Pagination is driven by `nextPageToken` exactly like the real API.
 */
export async function createMockGoogleServer(initial?: Partial<MockGoogleState>): Promise<MockGoogleServer> {
  const state: MockGoogleState = {
    accounts: [{name: 'accounts/100', accountName: 'ReviewHub Café'}],
    locations: [
      {
        name: 'accounts/100/locations/201',
        title: 'Downtown',
        address: '1 Main St',
        metadata: {hasGoogleReview: true},
      },
      {
        name: 'accounts/100/locations/202',
        title: 'Riverside',
        address: '2 River Rd',
        metadata: {hasGoogleReview: true},
      },
    ],
    reviews: [
      {
        name: 'accounts/100/locations/201/reviews/r1',
        reviewId: 'r1',
        comment: 'Great coffee!',
        starRating: 'FIVE',
        reviewer: {displayName: 'Ada'},
        createTime: '2026-01-02T10:00:00Z',
        reviewReply: null,
      },
      {
        name: 'accounts/100/locations/201/reviews/r2',
        reviewId: 'r2',
        comment: 'Waited 40 minutes for a sandwich.',
        starRating: 'ONE',
        reviewer: {displayName: 'Bea'},
        createTime: '2026-01-03T10:00:00Z',
        reviewReply: null,
      },
      {
        name: 'accounts/100/locations/202/reviews/r3',
        reviewId: 'r3',
        comment: 'Le service était parfait.',
        starRating: 'FOUR',
        reviewer: {displayName: 'Chloé'},
        createTime: '2026-01-04T10:00:00Z',
        reviewReply: null,
      },
    ],
    replyCalls: [],
    tokenRequests: 0,
    ...initial,
  };

  const server: Server = createServer(async (request, response) => {
    const url = new URL(request.url ?? '/', 'http://127.0.0.1');
    const path = decodeURIComponent(url.pathname);

    if (path === '/token' && request.method === 'POST') {
      state.tokenRequests += 1;
      const body = await readBody(request);
      if (body.includes('grant_type=refresh_token')) {
        json(response, 200, {
          access_token: 'refreshed-access-token',
          expires_in: 3600,
          scope: 'https://www.googleapis.com/auth/business.manage',
          token_type: 'Bearer',
        });
        return;
      }
      if (body.includes('grant_type=authorization_code')) {
        json(response, 200, {
          access_token: 'mock-access-token',
          refresh_token: 'mock-refresh-token',
          expires_in: 3600,
          scope: 'https://www.googleapis.com/auth/business.manage',
          token_type: 'Bearer',
        });
        return;
      }
      json(response, 400, {error: 'invalid_grant'});
      return;
    }

    if (path === '/v4/accounts' && request.method === 'GET') {
      json(response, 200, {accounts: state.accounts});
      return;
    }

    const locationsMatch = /^\/v4\/accounts\/([^/]+)\/locations$/.exec(path);
    if (locationsMatch && request.method === 'GET') {
      const pageToken = url.searchParams.get('pageToken');
      if (!pageToken) {
        json(response, 200, {locations: state.locations, nextPageToken: 'locations-page-2'});
        return;
      }
      json(response, 200, {locations: [], nextPageToken: null});
      return;
    }

    const reviewsMatch = /^\/v4\/accounts\/([^/]+)\/locations\/([^/]+)\/reviews$/.exec(path);
    if (reviewsMatch && request.method === 'GET') {
      const locationName = `accounts/${reviewsMatch[1]}/locations/${reviewsMatch[2]}`;
      const pageToken = url.searchParams.get('pageToken');
      const forLocation = state.reviews.filter((review) => review.name.startsWith(`${locationName}/`));
      if (!pageToken) {
        json(response, 200, {reviews: forLocation.slice(0, 1), nextPageToken: 'reviews-page-2'});
        return;
      }
      json(response, 200, {reviews: forLocation.slice(1), nextPageToken: null});
      return;
    }

    const replyMatch = /^\/v4\/accounts\/([^/]+)\/locations\/([^/]+)\/reviews\/([^/]+)\/reply$/.exec(path);
    if (replyMatch) {
      const reviewName = `accounts/${replyMatch[1]}/locations/${replyMatch[2]}/reviews/${replyMatch[3]}`;
      const review = state.reviews.find((item) => item.name === reviewName);
      if (!review) {
        json(response, 404, {error: {message: 'Review not found'}});
        return;
      }
      if (request.method === 'DELETE') {
        state.replyCalls.push({method: 'DELETE', reviewName});
        review.reviewReply = null;
        response.writeHead(204);
        response.end();
        return;
      }
      if (request.method === 'PUT') {
        const body = await readBody(request);
        const parsed = JSON.parse(body) as {reply?: {comment?: string}};
        const comment = parsed.reply?.comment ?? '';
        state.replyCalls.push({method: 'PUT', reviewName, comment});
        if (state.failNextReply && state.failNextReply > 0) {
          state.failNextReply -= 1;
          json(response, 500, {error: {message: 'upstream exploded'}});
          return;
        }
        review.reviewReply = {comment, updateTime: '2026-02-01T00:00:00Z'};
        json(response, 200, {reply: {comment, updateTime: '2026-02-01T00:00:00Z'}});
        return;
      }
    }

    json(response, 404, {error: {message: `No mock route for ${request.method} ${path}`}});
  });

  await new Promise<void>((resolve) => server.listen(0, '127.0.0.1', resolve));
  const address = server.address() as AddressInfo;
  const base = `http://127.0.0.1:${address.port}`;

  return {
    baseUrl: base,
    tokenUrl: `${base}/token`,
    state,
    close: () => new Promise<void>((resolve) => server.close(() => resolve())),
  };
}

export interface MockFacebookState {
  pages: Array<{id: string; name: string; category: string; access_token: string; tasks: string[]}>;
  ratings: Record<string, Array<{id: string; recommendation_type: string; review_text?: string; created_time?: string; has_rating?: boolean; reviewer?: {name: string}}>>;
  failRatingsFor: string[];
  ratingCalls: string[];
  scopes: string[];
  tokenExpiresAt: number;
}

export interface MockFacebookServer {
  baseUrl: string;
  state: MockFacebookState;
  close: () => Promise<void>;
}

export async function createMockFacebookServer(initial?: Partial<MockFacebookState>): Promise<MockFacebookServer> {
  const state: MockFacebookState = {
    pages: [
      {id: 'page-1', name: 'Café Downtown', category: 'Cafe', access_token: 'page-token-1', tasks: ['CREATE_CONTENT', 'MODERATE']},
      {id: 'page-2', name: 'Café Riverside', category: 'Cafe', access_token: 'page-token-2', tasks: ['MODERATE']},
    ],
    ratings: {
      'page-1': [
        {id: 'rec-1', recommendation_type: 'positive', review_text: 'Best latte in town', created_time: '2026-03-01T09:00:00Z', has_rating: false, reviewer: {name: 'Nadia'}},
        {id: 'rec-2', recommendation_type: 'negative', review_text: 'Rude staff', created_time: '2026-03-02T09:00:00Z', has_rating: false, reviewer: {name: 'Sam'}},
      ],
      'page-2': [
        {id: 'rec-3', recommendation_type: 'positive', review_text: 'Lovely view', created_time: '2026-03-03T09:00:00Z', has_rating: false, reviewer: {name: 'Tomas'}},
      ],
    },
    failRatingsFor: [],
    ratingCalls: [],
    scopes: ['pages_show_list', 'pages_read_user_content'],
    tokenExpiresAt: Math.floor(Date.now() / 1000) + 3600,
    ...initial,
  };

  const server: Server = createServer(async (request, response) => {
    const url = new URL(request.url ?? '/', 'http://127.0.0.1');
    const path = url.pathname.replace(/^\/v26\.0/, '');

    if (path === '/oauth/access_token') {
      const code = url.searchParams.get('code');
      const grant = url.searchParams.get('grant_type');
      if (grant === 'fb_exchange_token') {
        json(response, 200, {access_token: 'fb-long-lived-token', expires_in: 5184000});
        return;
      }
      if (code) {
        json(response, 200, {access_token: 'fb-short-lived-token', expires_in: 3600});
        return;
      }
      json(response, 400, {error: {message: 'Missing code', code: 1}});
      return;
    }

    if (path === '/debug_token') {
      json(response, 200, {
        data: {is_valid: true, expires_at: state.tokenExpiresAt, user_id: 'fb-user-1', scopes: state.scopes},
      });
      return;
    }

    if (path === '/me/accounts') {
      json(response, 200, {data: state.pages});
      return;
    }

    const ratingsMatch = /^\/([^/]+)\/ratings$/.exec(path);
    if (ratingsMatch) {
      const pageId = ratingsMatch[1];
      state.ratingCalls.push(pageId);
      if (state.failRatingsFor.includes(pageId)) {
        json(response, 400, {error: {message: 'Recommendation fields are deprecated for v22.0 and later', code: 12}});
        return;
      }
      const cursor = url.searchParams.get('after');
      const all = state.ratings[pageId] ?? [];
      if (!cursor) {
        json(response, 200, {data: all.slice(0, 1), paging: {cursors: {after: 'page-2'}, next: 'https://example.invalid/next'}});
        return;
      }
      json(response, 200, {data: all.slice(1), paging: {cursors: {}, next: null}});
      return;
    }

    const permissionsMatch = /^\/([^/]+)\/permissions$/.exec(path);
    if (permissionsMatch && request.method === 'DELETE') {
      json(response, 200, {success: true});
      return;
    }

    json(response, 404, {error: {message: `No mock route for ${request.method} ${path}`, code: 803}});
  });

  await new Promise<void>((resolve) => server.listen(0, '127.0.0.1', resolve));
  const address = server.address() as AddressInfo;
  const baseUrl = `http://127.0.0.1:${address.port}`;

  return {
    baseUrl,
    state,
    close: () => new Promise<void>((resolve) => server.close(() => resolve())),
  };
}
