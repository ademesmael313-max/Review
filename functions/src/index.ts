import {initializeApp} from 'firebase-admin/app';
import {onCall, type CallableRequest} from 'firebase-functions/v2/https';
import {defineSecret} from 'firebase-functions/params';
import {createAiClientFromEnv} from './aiClient';
import {handleDraftReply} from './draftReply';
import {FirestoreRateLimiter} from './rateLimit';

initializeApp();

const aiApiKey = defineSecret('AI_API_KEY');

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

export {handleDraftReply};
