# Alerts and subscriptions

## Backend jobs

| Job | Schedule | What it does |
| --- | --- | --- |
| `scheduledSync` | every 15 minutes | Syncs Google and Facebook for every account. Each account and each source is isolated: a failure is recorded and the run continues. New bad, unanswered reviews trigger one push per device. |
| `weeklyDigest` | Mondays 08:00 UTC | Sends a weekly summary to accounts with `weeklyDigest` enabled. |

Alerts are de-duplicated with `alertedAt` on the review, so a review is pushed once even if
several syncs see it.

## Push

`registerPushToken` stores an FCM token per device. Each bad-review push carries:

```json
{
  "data": {
    "type": "bad_review",
    "reviewId": "…",
    "locationId": "…",
    "route": "review/<reviewId>"
  }
}
```

`ReviewHubMessagingService` opens `MainActivity` with `EXTRA_REVIEW_ID`, and
`ReviewHubApp` navigates straight to that review. Quiet hours are evaluated server-side
(`isWithinQuietHours`, wrapping midnight) in the owner's `timeZone`.

## Google review notifications

`registerGoogleNotifications` calls the Business Profile `accounts.patch` operation with a
`notificationSetting.pubsubTopic`, and `googleReviewNotification` accepts the Pub/Sub push
(guarded by the `GOOGLE_NOTIFICATION_SECRET` header) and runs the normal sync. The webhook
is an accelerator, never a second source of truth.

## Billing

`BillingProvider` (Android) and `BillingProvider` (server) keep store access behind an
interface:

- Free trial, then 1 / 3 / 10 location tiers.
- Product ids, tiers and trial length live in Firestore `billing/config` (store
  configuration). **Prices never appear in code** — Play supplies localized prices through
  `queryProductDetails`.
- Every purchase is verified server-side against the Google Play Developer API
  (`purchases.subscriptionsv2`/`purchases.subscriptions`) using a service-account JWT
  (`PLAY_SERVICE_ACCOUNT_JSON`). The entitlement is stored at
  `accounts/{uid}/subscriptions/{purchaseToken}`.
- `restorePurchases` re-verifies the tokens Play reports, so reinstalls and new devices
  recover access. Canceled subscriptions stay entitled until the paid period ends.
- `getBillingPlans` returns product ids, tiers, locations and trial days only.

## Configuration

| Setting | Where | Default |
| --- | --- | --- |
| `PLAY_SERVICE_ACCOUNT_JSON` | function secret | none (billing disabled) |
| `ANDROID_PACKAGE_NAME` | function env | `com.reviewhub.app` |
| `GOOGLE_REVIEWS_PUBSUB_TOPIC` | function env | none (notification registration reports not configured) |
| `GOOGLE_NOTIFICATION_SECRET` | function secret | none (webhook rejects every request) |
| `BILLING_ENABLED` | `app/build.gradle.kts` | `false` (demo provider) |
| `FIREBASE_ENABLED` | `app/build.gradle.kts` | `false` (demo alerts repository) |
