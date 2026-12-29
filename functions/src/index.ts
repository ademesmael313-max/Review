import {initializeApp} from 'firebase-admin/app';
import {onCall, onRequest, type CallableRequest} from 'firebase-functions/v2/https';
import {defineSecret} from 'firebase-functions/params';
import {
  getAccountStatus as getAccountStatusHandler,
  listGoogleLocationsForAccount,
  setSelectedLocations,
} from './accountHandlers';
import {createAiClientFromEnv} from './aiClient';
import {googleConfigFromEnv, type AccountDeps} from './accountDeps';
import {createTokenCipher} from './crypto';
import {handleDraftReply} from './draftReply';
import {FirestoreAccountStore} from './firestoreStore';
import {createGoogleBusinessClient} from './googleClient';
import {moderateReply} from './moderation';
import {createOauthState, handleOauthCallback} from './oauth';
import {FirestoreRateLimiter} from './rateLimit';
import {deleteReply, listReplyStates, submitReply, updateReply} from './replies';
import {syncReviews} from './syncReviews';

initializeApp();

const aiApiKey = defineSecret('AI_API_KEY');
const googleClientId = defineSecret('GOOGLE_CLIENT_ID');
const googleClientSecret = defineSecret('GOOGLE_CLIENT_SECRET');
const tokenEncryptionKey = defineSecret('TOKEN_ENCRYPTION_KEY');

const DEFAULT_MODEL = 'gpt-4o-mini';

export const draftReply = onCall(
  {
    region: 'us-central1',
    enforceAppCheck: true,
    secrets: [aiApiKey],
    timeoutSeconds: 30,
    memory: '512MiB',
    maxInstances: 10,
  },
  async (request: CallableRequest<unknown>) => {
    const deps = {
      ai: createAiClientFromEnv(),
      rateLimiter: new FirestoreRateLimiter(),
      model: process.env.AI_MODEL ?? DEFAULT_MODEL,
    };
    return handleDraftReply(
      request.data,
      {
        auth: request.auth ? {uid: request.auth.uid} : null,
        app: request.app ? {appId: request.app.appId} : null,
      },
      deps,
    );
  },
);

function accountDeps(): AccountDeps {
  const config = googleConfigFromEnv();
  return {
    store: new FirestoreAccountStore(),
    cipher: createTokenCipher(tokenEncryptionKey.value()),
    config,
    createClient: (accessToken: string) =>
      createGoogleBusinessClient({
        baseUrl: config.apiBaseUrl,
        tokenUrl: config.tokenUrl,
        accessToken,
        clientId: googleClientId.value(),
        clientSecret: googleClientSecret.value(),
      }),
  };
}

function contextOf(request: CallableRequest<unknown>) {
  return {
    auth: request.auth ? {uid: request.auth.uid} : null,
    app: request.app ? {appId: request.app.appId} : null,
  };
}

const callableOptions = {
  region: 'us-central1',
  enforceAppCheck: true,
  secrets: [googleClientId, googleClientSecret, tokenEncryptionKey],
  timeoutSeconds: 60,
  memory: '512MiB' as const,
  maxInstances: 10,
};

export const getGoogleAuthUrl = onCall(callableOptions, async (request: CallableRequest<unknown>) => {
  if (!request.auth?.uid) {
    return {error: 'unauthenticated'};
  }
  const {state, url} = await createOauthState(accountDeps(), request.auth.uid);
  return {state, url};
});

export const googleOAuthCallback = onRequest(
  {region: 'us-central1', secrets: [googleClientId, googleClientSecret, tokenEncryptionKey]},
  async (request, response) => {
    const appUrl = process.env.OAUTH_SUCCESS_URL ?? 'reviewhub://accounts/connected';
    try {
      await handleOauthCallback(accountDeps(), {
        code: request.query.code,
        state: request.query.state,
      });
      response.redirect(`${appUrl}?status=connected`);
    } catch (error) {
      const message = encodeURIComponent((error as Error).message);
      response.redirect(`${appUrl}?status=error&message=${message}`);
    }
  },
);

export const listGoogleLocations = onCall(callableOptions, async (request: CallableRequest<unknown>) => {
  return listGoogleLocationsForAccount(accountDeps(), contextOf(request));
});

export const setGoogleLocations = onCall(callableOptions, async (request: CallableRequest<unknown>) => {
  const data = (request.data ?? {}) as {locationIds?: unknown};
  if (!Array.isArray(data.locationIds)) {
    return {error: 'invalid-argument'};
  }
  const locations = await setSelectedLocations(
    accountDeps(),
    contextOf(request).auth?.uid ?? '',
    data.locationIds.filter((id): id is string => typeof id === 'string'),
  );
  return {locations};
});

export const getAccountStatus = onCall(callableOptions, async (request: CallableRequest<unknown>) => {
  return getAccountStatusHandler(accountDeps(), contextOf(request));
});

export const syncGoogleReviews = onCall(callableOptions, async (request: CallableRequest<unknown>) => {
  const uid = contextOf(request).auth?.uid ?? '';
  return syncReviews(accountDeps(), uid);
});

export const submitGoogleReply = onCall(callableOptions, async (request: CallableRequest<unknown>) => {
  return submitReply(accountDeps(), contextOf(request), request.data as never);
});

export const updateGoogleReply = onCall(callableOptions, async (request: CallableRequest<unknown>) => {
  return updateReply(accountDeps(), contextOf(request), request.data as never);
});

export const deleteGoogleReply = onCall(callableOptions, async (request: CallableRequest<unknown>) => {
  return deleteReply(accountDeps(), contextOf(request), request.data as never);
});

export const listGoogleReplyStates = onCall(callableOptions, async (request: CallableRequest<unknown>) => {
  return {replies: await listReplyStates(accountDeps(), contextOf(request))};
});

export {
  handleDraftReply,
  handleOauthCallback,
  moderateReply,
  submitReply,
  updateReply as updateReplyHandler,
  deleteReply as deleteReplyHandler,
  listReplyStates,
  syncReviews as syncReviewsHandler,
  setSelectedLocations as setSelectedLocationsHandler,
  listGoogleLocationsForAccount,
};
