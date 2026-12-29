import {readFileSync} from 'node:fs';
import {resolve} from 'node:path';
import {
  assertFails,
  assertSucceeds,
  initializeTestEnvironment,
  type RulesTestEnvironment,
} from '@firebase/rules-unit-testing';

const PROJECT_ID = 'reviewhub-rules-test';
const RULES = readFileSync(resolve(__dirname, '../../firestore.rules'), 'utf8');

let testEnv: RulesTestEnvironment;

beforeAll(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {rules: RULES},
  });
});

afterAll(async () => {
  await testEnv?.cleanup();
});

beforeEach(async () => {
  await testEnv.clearFirestore();
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection('accounts').doc('owner-a').set({
      email: 'a@example.com',
      displayName: 'Owner A',
      selectedLocationIds: ['201'],
    });
    await db.collection('accounts').doc('owner-a').collection('connections').doc('google').set({
      accessTokenEnc: 'v1.abc',
      refreshTokenEnc: 'v1.def',
      expiresAt: 1,
      scopes: [],
      connectedAt: 1,
    });
    await db.collection('accounts').doc('owner-a').collection('locations').doc('201').set({
      title: 'Downtown',
      selected: true,
    });
    await db.collection('accounts').doc('owner-a').collection('reviews').doc('r1').set({
      comment: 'Great coffee',
      replyStatus: 'approved',
      replyComment: 'Thanks!',
    });
    await db.collection('oauthStates').doc('state-1').set({uid: 'owner-a', expiresAt: 9999999999999, used: false});
    await db.collection('rateLimits').doc('owner-a').set({minuteCount: 1, dayCount: 1});
    await db.collection('accounts').doc('owner-b').set({email: 'b@example.com'});
  });
});

describe('Firestore rules', () => {
  it('lets an owner read their own account, locations and reviews', async () => {
    const db = testEnv.authenticatedContext('owner-a').firestore();
    await assertSucceeds(db.collection('accounts').doc('owner-a').get());
    await assertSucceeds(db.collection('accounts').doc('owner-a').collection('locations').doc('201').get());
    await assertSucceeds(db.collection('accounts').doc('owner-a').collection('reviews').doc('r1').get());
    await assertSucceeds(db.collection('accounts').doc('owner-a').collection('reviews').get());
  });

  it('blocks cross-account reads', async () => {
    const db = testEnv.authenticatedContext('owner-a').firestore();
    await assertFails(db.collection('accounts').doc('owner-b').get());
    await assertFails(db.collection('accounts').doc('owner-b').collection('reviews').doc('r1').get());
    await assertFails(db.collection('accounts').doc('owner-b').collection('locations').doc('201').get());
  });

  it('blocks unauthenticated reads', async () => {
    const db = testEnv.unauthenticatedContext().firestore();
    await assertFails(db.collection('accounts').doc('owner-a').get());
    await assertFails(db.collection('accounts').doc('owner-a').collection('reviews').get());
  });

  it('never exposes encrypted OAuth tokens', async () => {
    const owner = testEnv.authenticatedContext('owner-a').firestore();
    await assertFails(
      owner.collection('accounts').doc('owner-a').collection('connections').doc('google').get(),
    );
    const other = testEnv.authenticatedContext('owner-b').firestore();
    await assertFails(
      other.collection('accounts').doc('owner-a').collection('connections').doc('google').get(),
    );
  });

  it('does not allow clients to write their own data', async () => {
    const db = testEnv.authenticatedContext('owner-a').firestore();
    await assertFails(
      db.collection('accounts').doc('owner-a').collection('reviews').doc('r1').update({replyComment: 'hacked'}),
    );
    await assertFails(
      db.collection('accounts').doc('owner-a').set({email: 'new@example.com'}),
    );
    await assertFails(
      db.collection('accounts').doc('owner-a').collection('locations').doc('202').set({title: 'Fake'}),
    );
  });

  it('keeps backend-only collections closed', async () => {
    const owner = testEnv.authenticatedContext('owner-a').firestore();
    await assertFails(owner.collection('oauthStates').doc('state-1').get());
    await assertFails(owner.collection('rateLimits').doc('owner-a').get());
    await assertFails(owner.collection('oauthStates').doc('state-1').set({uid: 'owner-a'}));
  });

  it('denies unknown collections', async () => {
    const owner = testEnv.authenticatedContext('owner-a').firestore();
    await assertFails(owner.collection('secrets').doc('anything').get());
    await assertFails(owner.collection('secrets').doc('anything').set({}));
  });
});
