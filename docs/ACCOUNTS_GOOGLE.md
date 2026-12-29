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

## Facebook Pages (Phase 5)

Phase 0 concluded that Meta deprecated Recommendation fields for Graph v22.0+ (error 12)
and documents no recommendation reply operation (`docs/feasibility.md`). Phase 5 therefore
ships Facebook with explicit capability states rather than pretending the write works.

| Capability | State | Behaviour |
| --- | --- | --- |
| Page login | available | Facebook Login for Business requesting only `pages_show_list, pages_read_user_content`. |
| Recommendation reading | unavailable | `syncFacebookReviews` returns `unavailable` with the reason and makes no Graph call until `FACEBOOK_READ_ENABLED=true` and a real-Page test passes. |
| Recommendation reply | unavailable | No reply callable exists. The UI offers **Copy reply** and **Open in Facebook** instead. |

- Page tokens and the long-lived user token are stored encrypted with the same
  `TOKEN_ENCRYPTION_KEY`; the user token is validated with `debug_token` at connect time.
- An expired token makes `facebookStatus.needsReconnect` true; stored Pages stay visible so
  the reconnect banner has context, and sync reports `not-connected` with the reason.
- Sync is per Page and isolated: a failure is collected in `failures` and never stops the
  other Pages or the Google source.
- Copy/open actions are recorded as `manualCopiedAt` / `manualOpenedAt` audit fields. They
  never mark a reply as posted.

Configuration: `FACEBOOK_APP_ID`, `FACEBOOK_APP_SECRET`, `FACEBOOK_REDIRECT_URI`,
`FACEBOOK_API_BASE_URL` (default `https://graph.facebook.com`), `FACEBOOK_API_VERSION`
(default `v26.0`), `FACEBOOK_READ_ENABLED` (default `false`), `FACEBOOK_SUCCESS_URL`.
