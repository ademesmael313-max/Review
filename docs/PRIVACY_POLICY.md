# ReviewHub privacy policy

_Last updated: 2026-12-28. This document is the source for the privacy policy URL shown in
the app (Settings → Accounts → Privacy & data)._

## What we collect

| Data | Why | Where it lives |
| --- | --- | --- |
| Account identifier (Firebase Auth UID), email and display name | Sign-in and to scope your data to your account | Firestore `accounts/{uid}` |
| Review content and reviewer display names from Google Business Profile and Facebook Pages | The core product: triaging and replying to reviews | Firestore `accounts/{uid}/reviews` |
| Business Profile / Page identifiers and names | Location and Page selection | Firestore `accounts/{uid}/locations`, `accounts/{uid}/pages` |
| OAuth access and refresh tokens | Syncing reviews on your behalf | Firestore `accounts/{uid}/connections`, AES-256-GCM encrypted with a server-only key |
| Device push tokens | Sending review alerts | Firestore `accounts/{uid}/devices` |
| Notification preferences (quiet hours, digest) | Respecting your alert settings | Firestore `accounts/{uid}/prefs/notifications` |
| Subscription records (product id, state, expiry, order id) | Entitlement and restore | Firestore `accounts/{uid}/subscriptions` |
| Crash reports and diagnostics | Stability | Crashlytics, when crash reporting is enabled |

## What we do not do

- We do not sell data.
- We do not post a reply without an explicit owner action. AI drafts are never sent
  automatically.
- We do not scrape review pages or automate the Google/Facebook interfaces.
- We do not use review content for advertising.

## Retention

- Google review content is refreshed or deleted within 30 days, in line with Google's
  content-storage policy.
- Facebook content retention is limited to what Meta's platform terms allow; the sync is
  capability-gated and can be disabled per account.
- Deleting your account removes every Firestore document listed above and the Firebase Auth
  user, and revokes stored provider tokens where the provider supports it.

## Your controls

- **Delete account and data**: Settings → Accounts → Privacy & data → Delete account and
  data. This is irreversible.
- **Disconnect a provider**: revokes the stored token and removes the connection.
- **Alerts**: quiet hours, per-alert-type switches and the weekly digest.
- **Export**: contact the address below.

## Security

Transport is TLS. Provider tokens are encrypted at rest with AES-256-GCM using a key held
only in Cloud Functions secret storage. Firestore rules let a client read only its own
account documents; all writes happen in the backend.

## Contact

privacy@reviewhub.example.com
