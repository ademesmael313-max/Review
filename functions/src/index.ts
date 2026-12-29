import {initializeApp} from 'firebase-admin/app';
import {getMessaging} from 'firebase-admin/messaging';
import {onCall, onRequest, type CallableRequest} from 'firebase-functions/v2/https';
import {onSchedule} from 'firebase-functions/v2/scheduler';
import {defineSecret} from 'firebase-functions/params';
import {
  getAccountStatus as getAccountStatusHandler,
  listGoogleLocationsForAccount,
  setSelectedLocations,
} from './accountHandlers';
import {
  getAlertSettings,
  getBillingPlans,
  getEntitlement,
  registerDeviceToken,
  restorePurchases,
  setAlertSettings,
  unregisterDeviceToken,
  verifyPurchase,
} from './alerts';
import {FirestoreAlertsStore, toStoredSubscription} from './alertsStore';
import {
  PlayBillingProvider,
  parseServiceAccount,
  type BillingProvider,
} from './billing';
import {createAiClientFromEnv} from './aiClient';
import {syncFacebookForUid} from './facebook';
import {googleConfigFromEnv, type AccountDeps} from './accountDeps';
import {createTokenCipher} from './crypto';
import {deleteAccountData, handleDeleteAccount} from './deletion';
import {handleDraftReply} from './draftReply';
import {createFacebookClient, facebookConfigFromEnv} from './facebookClient';
import {
  createFacebookAuthState,
  disconnectFacebook,
  getFacebookStatus,
  handleFacebookCallback,
  listFacebookPages,
  recordManualAction,
  setSelectedFacebookPages,
  syncFacebookRecommendations,
} from './facebook';
import {FirestoreAccountStore} from './firestoreStore';
import {createGoogleBusinessClient} from './googleClient';
import {moderateReply} from './moderation';
import {createOauthState, handleOauthCallback} from './oauth';
import {handleGoogleReviewNotification, runScheduledSync, runWeeklyDigest} from './scheduler';
import {FirestoreRateLimiter} from './rateLimit';
import {deleteReply, listReplyStates, submitReply, updateReply} from './replies';
import {syncReviews} from './syncReviews';

initializeApp();

const aiApiKey = defineSecret('AI_API_KEY');
const googleClientId = defineSecret('GOOGLE_CLIENT_ID');
const googleClientSecret = defineSecret('GOOGLE_CLIENT_SECRET');
const tokenEncryptionKey = defineSecret('TOKEN_ENCRYPTION_KEY');
const facebookAppId = defineSecret('FACEBOOK_APP_ID');
const facebookAppSecret = defineSecret('FACEBOOK_APP_SECRET');
const playServiceAccount = defineSecret('PLAY_SERVICE_ACCOUNT_JSON');
const googleNotificationSecret = defineSecret('GOOGLE_NOTIFICATION_SECRET');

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

function facebookDeps() {
  const config = facebookConfigFromEnv();
  return {
    store: new FirestoreAccountStore(),
    cipher: createTokenCipher(tokenEncryptionKey.value()),
    config,
    createClient: () =>
      createFacebookClient({
        baseUrl: config.apiBaseUrl,
        appId: facebookAppId.value(),
        appSecret: facebookAppSecret.value(),
        redirectUri: config.redirectUri,
        apiVersion: config.apiVersion,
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

export const getFacebookAuthUrl = onCall(
  {...callableOptions, secrets: [facebookAppId, facebookAppSecret, tokenEncryptionKey]},
  async (request: CallableRequest<unknown>) => {
    if (!request.auth?.uid) return {error: 'unauthenticated'};
    return createFacebookAuthState(facebookDeps(), request.auth.uid);
  },
);

export const facebookOAuthCallback = onRequest(
  {region: 'us-central1', secrets: [facebookAppId, facebookAppSecret, tokenEncryptionKey]},
  async (request, response) => {
    const appUrl = process.env.FACEBOOK_SUCCESS_URL ?? 'reviewhub://accounts/facebook';
    try {
      await handleFacebookCallback(facebookDeps(), {code: request.query.code, state: request.query.state});
      response.redirect(`${appUrl}?status=connected`);
    } catch (error) {
      response.redirect(`${appUrl}?status=error&message=${encodeURIComponent((error as Error).message)}`);
    }
  },
);

export const facebookPages = onCall(
  {...callableOptions, secrets: [facebookAppId, facebookAppSecret, tokenEncryptionKey]},
  async (request: CallableRequest<unknown>) => listFacebookPages(facebookDeps(), contextOf(request)),
);

export const setFacebookPages = onCall(
  {...callableOptions, secrets: [facebookAppId, facebookAppSecret, tokenEncryptionKey]},
  async (request: CallableRequest<unknown>) => {
    const data = (request.data ?? {}) as {pageIds?: unknown};
    if (!Array.isArray(data.pageIds)) return {error: 'invalid-argument'};
    return setSelectedFacebookPages(
      facebookDeps(),
      contextOf(request),
      data.pageIds.filter((id): id is string => typeof id === 'string'),
    );
  },
);

export const syncFacebookReviews = onCall(
  {...callableOptions, secrets: [facebookAppId, facebookAppSecret, tokenEncryptionKey]},
  async (request: CallableRequest<unknown>) => syncFacebookRecommendations(facebookDeps(), contextOf(request)),
);

export const facebookStatus = onCall(
  {...callableOptions, secrets: [facebookAppId, facebookAppSecret, tokenEncryptionKey]},
  async (request: CallableRequest<unknown>) => getFacebookStatus(facebookDeps(), contextOf(request)),
);

export const disconnectFacebookAccount = onCall(
  {...callableOptions, secrets: [facebookAppId, facebookAppSecret, tokenEncryptionKey]},
  async (request: CallableRequest<unknown>) => disconnectFacebook(facebookDeps(), contextOf(request)),
);

export const recordFacebookManualAction = onCall(
  {...callableOptions, secrets: [facebookAppId, facebookAppSecret, tokenEncryptionKey]},
  async (request: CallableRequest<unknown>) => recordManualAction(facebookDeps(), contextOf(request), request.data as never),
);

function alertsDeps() {
  const config = {
    packageName: process.env.ANDROID_PACKAGE_NAME ?? 'com.reviewhub.app',
  };
  const serviceAccountJson = process.env.PLAY_SERVICE_ACCOUNT_JSON;
  const billing: BillingProvider | null = serviceAccountJson
    ? new PlayBillingProvider({
        packageName: config.packageName,
        serviceAccount: parseServiceAccount(serviceAccountJson),
      })
    : null;
  return {
    store: new FirestoreAlertsStore(),
    billing,
    push: {
      send: async (payload: {token: string; notification: {title: string; body: string}; data: Record<string, string>}) => {
        await getMessaging().send({
          token: payload.token,
          notification: payload.notification,
          data: payload.data,
        });
      },
    },
  };
}

export const registerPushToken = onCall(
  {...callableOptions, secrets: [playServiceAccount, googleClientId, googleClientSecret, tokenEncryptionKey]},
  async (request: CallableRequest<unknown>) => registerDeviceTokenHandler(request),
);

async function registerDeviceTokenHandler(request: CallableRequest<unknown>) {
  const data = (request.data ?? {}) as {token?: unknown; platform?: unknown};
  return registerDeviceToken(alertsDeps(), contextOf(request), data);
}

export const unregisterPushToken = onCall(callableOptions, async (request: CallableRequest<unknown>) => {
  const data = (request.data ?? {}) as {token?: unknown};
  return unregisterDeviceToken(alertsDeps(), contextOf(request), data);
});

export const alertSettings = onCall(callableOptions, async (request: CallableRequest<unknown>) => {
  return getAlertSettings(alertsDeps(), contextOf(request));
});

export const saveAlertSettings = onCall(callableOptions, async (request: CallableRequest<unknown>) => {
  return setAlertSettings(alertsDeps(), contextOf(request), (request.data ?? {}) as never);
});

export const billingPlans = onCall(
  {...callableOptions, secrets: [playServiceAccount]},
  async (request: CallableRequest<unknown>) => getBillingPlans(alertsDeps(), contextOf(request)),
);

export const verifyPlayPurchase = onCall(
  {...callableOptions, secrets: [playServiceAccount]},
  async (request: CallableRequest<unknown>) => {
    const data = (request.data ?? {}) as {purchaseToken?: unknown; productId?: unknown};
    const result = await verifyPurchase(alertsDeps(), contextOf(request), data);
    return {entitlement: result.entitlement};
  },
);

export const restorePlayPurchases = onCall(
  {...callableOptions, secrets: [playServiceAccount]},
  async (request: CallableRequest<unknown>) => {
    const data = (request.data ?? {}) as {purchases?: unknown};
    return restorePurchases(alertsDeps(), contextOf(request), data);
  },
);

export const billingEntitlement = onCall(
  {...callableOptions, secrets: [playServiceAccount]},
  async (request: CallableRequest<unknown>) => getEntitlement(alertsDeps(), contextOf(request)),
);

export const registerGoogleNotifications = onCall(callableOptions, async (request: CallableRequest<unknown>) => {
  const uid = contextOf(request).auth?.uid ?? '';
  const accessToken = await getValidAccessTokenForIndex(uid);
  const client = accountDeps().createClient(accessToken);
  const accounts = await client.listAccounts();
  const topic = process.env.GOOGLE_REVIEWS_PUBSUB_TOPIC ?? '';
  if (!topic) return {registered: false, reason: 'GOOGLE_REVIEWS_PUBSUB_TOPIC is not configured.'};
  for (const account of accounts.items) {
    await client.setNotificationSetting(account.name, topic);
  }
  return {registered: true, accounts: accounts.items.length};
});

async function getValidAccessTokenForIndex(uid: string): Promise<string> {
  const {getValidAccessToken} = await import('./connections');
  return getValidAccessToken(accountDeps(), uid);
}

export const googleReviewNotification = onRequest(
  {region: 'us-central1', secrets: [googleNotificationSecret]},
  async (request, response) => {
    const result = await handleGoogleReviewNotification(
      {
        secret: googleNotificationSecret.value(),
        sync: (uid: string) => syncReviews(accountDeps(), uid).then(() => undefined),
        accountUids: () => new FirestoreAlertsStore().listAccountUids(),
      },
      request.headers as Record<string, string | undefined>,
      request.body,
    );
    response.status(result.status === 'unauthorized' ? 401 : 200).json(result);
  },
);

export const scheduledSync = onSchedule('every 15 minutes', async () => {
  const deps = schedulerDeps();
  await runScheduledSync(deps);
});

export const weeklyDigest = onSchedule('0 8 * * 1', async () => {
  const deps = schedulerDeps();
  await runWeeklyDigest(deps);
});

function schedulerDeps() {
  return {
    accountStore: new FirestoreAccountStore(),
    alertsStore: new FirestoreAlertsStore(),
    push: alertsDeps().push,
    sources: [
      {name: 'google' as const, sync: (uid: string) => syncReviews(accountDeps(), uid).then(() => undefined)},
      {name: 'facebook' as const, sync: (uid: string) => syncFacebookForUid(facebookDeps(), uid).then(() => undefined)},
    ],
  };
}

export const deleteAccount = onCall(callableOptions, async (request: CallableRequest<unknown>) => {
  return handleDeleteAccount(contextOf(request));
});

export {
  handleDraftReply,
  deleteAccountData,
  handleDeleteAccount,
  handleOauthCallback,
  moderateReply,
  submitReply,
  updateReply as updateReplyHandler,
  deleteReply as deleteReplyHandler,
  listReplyStates,
  syncReviews as syncReviewsHandler,
  setSelectedLocations as setSelectedLocationsHandler,
  runScheduledSync,
  runWeeklyDigest,
  handleGoogleReviewNotification,
  listGoogleLocationsForAccount,
};
