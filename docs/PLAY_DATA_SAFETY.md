# Play Data safety answers

Answers for Play Console → App content → Data safety. Review whenever a data type changes.

## Data collected

| Data type | Collected | Shared | Purpose | Optional | Encrypted in transit |
| --- | --- | --- | --- | --- | --- |
| Name | Yes | No | Account management | No | Yes |
| Email address | Yes | No | Account management, developer communications | No | Yes |
| User IDs (Firebase UID) | Yes | No | Account management, app functionality | No | Yes |
| Photos / videos | No | No | — | — | — |
| Location (approximate / precise) | No | No | — | — | — |
| Web browsing history | No | No | — | — | — |
| App activity (in-app actions) | Yes (review triage and reply state) | No | App functionality, analytics-free | No | Yes |
| App info and performance (crash logs, diagnostics) | Yes, when crash reporting is enabled | No | App functionality, crash reporting | Yes | Yes |
| Device or other IDs (FCM token) | Yes | No | Push notifications | Yes | Yes |
| Purchase history (subscription product id, state, order id) | Yes | No | App functionality | No | Yes |

Notes for the form:

- **Data encrypted in transit**: yes (HTTPS everywhere).
- **Data deletion request**: yes — in-app "Delete account and data" plus a contact address.
- Review content synced from Google Business Profile and Facebook Pages is user-generated
  content belonging to third parties. It is stored only to operate the owner's account and
  is deleted with the account; Google content is refreshed or deleted within 30 days.
- No data is sold or shared with third parties for advertising. Google Play Billing
  processes purchases; the app receives only the purchase token and verification result.

## Security practices

- Provider OAuth tokens are stored encrypted (AES-256-GCM) with a server-only key.
- Firestore rules restrict each client to its own account documents.
- All Google/Facebook API calls happen server-side; the app never holds provider tokens.
