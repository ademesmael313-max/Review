import {createGoogleBusinessClient, starRatingToNumber, type GoogleBusinessClient} from '../src/googleClient';
import {createMockGoogleServer, type MockGoogleServer} from './fakes';

describe('Google Business Profile client against a mock server', () => {
  let server: MockGoogleServer;
  let client: GoogleBusinessClient;

  beforeAll(async () => {
    server = await createMockGoogleServer();
    client = createGoogleBusinessClient({
      baseUrl: server.baseUrl,
      tokenUrl: server.tokenUrl,
      accessToken: 'mock-access-token',
      clientId: 'client-id',
      clientSecret: 'client-secret',
    });
  });

  afterAll(async () => {
    await server.close();
  });

  it('lists accounts and pages through locations', async () => {
    const accounts = await client.listAccounts();
    expect(accounts.items).toHaveLength(1);
    expect(accounts.items[0].name).toBe('accounts/100');

    const first = await client.listLocations('accounts/100');
    expect(first.items.map((location) => location.title)).toEqual(['Downtown', 'Riverside']);
    expect(first.nextPageToken).toBe('locations-page-2');

    const second = await client.listLocations('accounts/100', 'locations-page-2');
    expect(second.items).toHaveLength(0);
    expect(second.nextPageToken).toBeNull();
  });

  it('pages through reviews for a location', async () => {
    const first = await client.listReviews('accounts/100/locations/201');
    expect(first.items).toHaveLength(1);
    expect(first.nextPageToken).toBe('reviews-page-2');

    const second = await client.listReviews('accounts/100/locations/201', 'reviews-page-2');
    expect(second.items).toHaveLength(1);
    expect(second.items[0].comment).toContain('40 minutes');
    expect(second.nextPageToken).toBeNull();
  });

  it('creates, updates and deletes replies', async () => {
    const created = await client.createReply('accounts/100/locations/201/reviews/r1', 'Thanks!');
    expect(created.comment).toBe('Thanks!');
    const updated = await client.updateReply('accounts/100/locations/201/reviews/r1', 'Thanks again!');
    expect(updated.comment).toBe('Thanks again!');
    await client.deleteReply('accounts/100/locations/201/reviews/r1');
    expect(server.state.reviews.find((review) => review.reviewId === 'r1')?.reviewReply).toBeNull();
    expect(server.state.replyCalls.map((call) => call.method)).toEqual(['PUT', 'PUT', 'DELETE']);
  });

  it('refreshes access tokens', async () => {
    const tokens = await client.refreshAccessToken('mock-refresh-token');
    expect(tokens.accessToken).toBe('refreshed-access-token');
    expect(tokens.expiresAt).toBeGreaterThan(Date.now());
    expect(server.state.tokenRequests).toBe(1);
  });

  it('surfaces API errors with the status code', async () => {
    await expect(client.createReply('accounts/100/locations/201/reviews/missing', 'hi')).rejects.toMatchObject({
      status: 404,
    });
  });

  it('maps star ratings', () => {
    expect(starRatingToNumber('FIVE')).toBe(5);
    expect(starRatingToNumber('ONE')).toBe(1);
    expect(starRatingToNumber('4')).toBe(4);
    expect(starRatingToNumber(null)).toBeNull();
    expect(starRatingToNumber('SIX')).toBeNull();
  });
});
