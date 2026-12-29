# Accounts and Google Business Profile

## What lives where

| Layer | Responsibility |
| --- | --- |
| Firebase Auth (Android) | Identity only. The signed-in `uid` is the Firestore document id. |
| Cloud Functions | OAuth handshake, encrypted token storage, Google API calls, moderation, sync. |
| Firestore | `accounts/{uid}` profile, `connections/google` encrypted tokens, `locations/{id}`, `reviews/{id}`. |
| Android UI (`feature:accounts`) | Sign-in, location selection, sync, and pending/approved/rejected reply states with reasons. |

The app never calls Google directly: every Google request is made by a Cloud Function using
the owner's refresh token.

## OAuth flow

1. `getGoogleAuthUrl` (callable) stores a single-use `oauthStates/{state}` document and
   returns the Google consent URL.
2. The owner approves; Google redirects to `googleOAuthCallback` with `code` and `state`.
3. The callback consumes the state (expired or reused state is rejected), exchanges the
   code at `https://oauth2.googleapis.com/token`, and stores the refresh token with
   AES-256-GCM (`encryptSecret`) in `accounts/{uid}/connections/google`.
4. `getValidAccessToken` decrypts the access token, refreshing it (and re-encrypting the
   new pair) when it is within 60 seconds of expiry.

Scopes default to `business.manage`. Override with `GOOGLE_SCOPES`.

## Sync and replies

- `listGoogleLocations` pages through `/v4/accounts/{id}/locations` and keeps the owner's
  previous selection.
- `syncGoogleReviews` pages through `/v4/{location}/reviews` (`pageSize=50`) for each
  selected location, bounded at 5 pages / 250 reviews per call; `truncated` tells the UI to
  sync again.
- `submitGoogleReply` stores the reply as `pending`, runs `moderateReply`, then either
  marks it `rejected` with a reason or posts it and marks it `approved`. Google failures
  leave the reply `pending` with an `errorMessage` so the owner can retry.
- `updateGoogleReply` and `deleteGoogleReply` operate on an approved reply only.

### Reply states

| State | Meaning |
| --- | --- |
| `pending` | Awaiting moderation, awaiting Google, or a failed post that can be retried. |
| `approved` | Posted to Google. |
| `rejected` | Blocked by moderation; `reason` explains what to change. |

## Security rules

`firestore.rules` lets a signed-in owner read only `accounts/{their uid}` and its
`locations`/`reviews` subcollections. All writes, and every read of `connections` and
`oauthStates`, are denied for clients because the backend uses the Admin SDK.

Rules are tested against the Firestore emulator (`functions/test/firestoreRules.test.ts`)
in the `Firestore rules tests` CI job.

## Configuration

| Setting | Where | Default |
| --- | --- | --- |
| `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET` | function secrets | none |
| `TOKEN_ENCRYPTION_KEY` | function secret, base64 32 bytes | none |
| `GOOGLE_API_BASE_URL` | function env | `https://businessprofile.googleapis.com` |
| `GOOGLE_TOKEN_URL` | function env | `https://oauth2.googleapis.com/token` |
| `OAUTH_SUCCESS_URL` | function env | `reviewhub://accounts/connected` |
| `FIREBASE_ENABLED` | `app/build.gradle.kts` | `false` (demo repository) |
| `FIREBASE_PROJECT_ID`, `GOOGLE_WEB_CLIENT_ID` | `app/build.gradle.kts` | empty |

`FIREBASE_ENABLED=true` switches the app to `FirebaseAccountRepository`; the demo
repository keeps the Accounts screen usable without a Firebase project.

## Tests

```bash
cd functions
npm test                 # unit + mock Google server tests (no credentials needed)
npm run test:rules       # requires the Firestore emulator (see CI)
```
