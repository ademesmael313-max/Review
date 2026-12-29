# Review Hub platform feasibility

**Reviewed:** 2026-12-28
**Scope:** Phase 0 platform and project feasibility only. No live Google or Meta integration is implemented by this document.

Status meanings:

- **Confirmed** — the documented capability is available without a platform access approval, or the policy/behavior itself is confirmed.
- **Needs approval** — the capability is documented, but production use requires project/API access, user authorization, and/or App Review.
- **Unavailable** — the current official documentation does not provide a usable capability. A fallback is required.

## Capability matrix

| Capability | Status | Decision |
|---|---|---|
| Google Business Profile API project access | **Needs approval** | Request access for the production Google Cloud project. Approval also needs an owner/manager relationship with each connected profile. |
| Google review listing | **Needs approval** | `locations.reviews.list` is documented in Reviews API `v1alpha`; production use needs approved project quota, OAuth consent, and a verified location. |
| Google owner reply | **Needs approval** | `locations.reviews.updateReply` is documented in `v1alpha`; use only after explicit owner confirmation. |
| Google reply moderation states | **Confirmed** | `PENDING`, `APPROVED`, and `REJECTED` are documented; a rejected reply can include `policyViolation`. |
| Google quota behavior | **Confirmed** | Reviews API `v1alpha` has a documented default of 300 QPM. No Reviews API QPD limit is stated in the current table. |
| Google storage rules | **Confirmed** | Cached content is limited, temporary, secure, and must not be manipulated or aggregated. Retention must not exceed 30 calendar days. |
| Facebook `GET /{page-id}/ratings` | **Unavailable** | The Page Ratings page documents reading, but Recommendation fields are deprecated for Graph v22+ and the Recommendation page says such queries return error 12. Treat current Graph reading as unavailable until a real Page test proves otherwise. |
| Facebook permission for Page ratings | **Needs approval** | The endpoint names `pages_read_user_content`; production users outside app roles need Advanced Access through App Review. Approval cannot override Recommendation deprecation. |
| Facebook App Review | **Needs approval** | Required for public production users. Business Verification is required for Advanced Access; role-only development users are the exception. |
| Facebook recommendation reply | **Unavailable** | Page Ratings supports no create/update/delete operation, and Recommendation also supports no create/update/delete operation. No Graph reply endpoint is documented. |
| Copy-and-open fallback | **Confirmed** | Use Android clipboard and an official platform web/app surface. The owner manually pastes, reviews, and sends; no automation or scraping. |

## Google Business Profile Reviews API

### Access request and prerequisites

Google states that Business Profile APIs are not public and require project-level approval. The current prerequisites require the applicant to:

- manage a verified, active Business Profile for at least 60 days;
- have a website representing the business listed on that profile;
- use a Google Cloud project and provide its project number;
- submit the GBP API contact form as **Application for Basic API Access** using an email listed as an owner or manager.

A profile can be the applicant's own office/headquarters or one belonging to a client they manage. Google documents that the quota check distinguishes approval: 0 QPM means not approved, while 300 QPM indicates approval. Project approval does **not** grant access to every profile; the signed-in user must still have access to that particular profile.

After approval, enable `businessprofilereviews.googleapis.com` in the project. Only the backend should hold Google client secrets and refresh tokens. Android may hold Firebase Authentication state, but must not contain Google refresh tokens, API secrets, or AI keys.

**Implementation gate:** production Google listing/reply work remains **Needs approval** until the actual project is approved and consent has been tested with a real verified location.

Sources: [Prerequisites](https://developers.google.com/my-business/content/prereqs), [FAQ](https://developers.google.com/my-business/content/faq), [Basic setup](https://developers.google.com/my-business/content/basic-setup).

### OAuth scope

The documented scope is:

```text
https://www.googleapis.com/auth/business.manage
```

Use OAuth 2.0 authorization for private profile data. The merchant must sign in and grant consent; access can be revoked. For Review Hub, the backend should complete the Google authorization flow and store refresh credentials server-side. The Android app should never receive them.

Answering on behalf of a client requires that client's authorization. Review Hub additionally requires the owner to read the exact reply and tap **Send** before the backend invokes the reply operation.

Sources: [Reviews API — Before you begin](https://developers.google.com/my-business/content/reviews-api#before-you-begin), [OAuth overview](https://developers.google.com/my-business/content/oauth-overview), [API policies — Reviews](https://developers.google.com/my-business/content/policies#reviews).

### Listing

The current Reviews API guide documents this `v1alpha` operation for one location:

```http
GET https://businessprofilereviews.googleapis.com/v1alpha/locations/{locationId}/reviews?pageSize=50&orderBy=updateTime%20desc
```

Documented behavior:

- `pageSize` can request up to 50 reviews per page.
- Valid `orderBy` values are `rating`, `rating desc`, and `updateTime desc`; update-time descending is the default.
- `totalSize` reports the total count.
- `nextPageToken`, when present, is passed as `pageToken` for the next page.
- Reviews and replies are available only for verified locations. Listing an unverified location returns an empty list with `totalSize` 0.
- The guide also documents `locations.reviews.get`, multi-location `locations.searchReviews`, and `locations.getReviewSummary`.

The Review resource names use `locations/{locationId}/reviews/{reviewId}`; an account ID is not required in that resource name. Do not mix these fields with the older v4 resource model without a deliberate adapter decision.

**Alpha risk:** the guide explicitly labels this API `v1alpha` and warns that alpha features can change. Treat `v1alpha` as an integration risk, not as a stable production contract. Google also continues to document the older v4 review-data flow; any choice between them must be validated again during the integration phase rather than silently combining endpoints.

Source: [Reviews API v1alpha guide](https://developers.google.com/my-business/content/reviews-api), [v4 review-data guide](https://developers.google.com/my-business/content/review-data).

### Replying

The current guide documents:

```http
PATCH https://businessprofilereviews.googleapis.com/v1alpha/locations/{locationId}/reviews/{reviewId}/reply
```

with a JSON body containing `comment`. A successful call creates the reply or replaces an existing reply. The response does not include the final moderation result, so the app must not claim that a reply is approved merely because the write succeeded.

Review Hub's required flow is:

1. The owner reads the original review and the exact proposed reply.
2. The owner taps **Send**.
3. The app sends that one confirmed action to the backend.
4. The backend invokes Google and returns the write result.
5. A later read refreshes moderation state.

No background worker, AI draft, retry of stale text, or template may independently publish a reply. A network retry must replay only the same confirmed action under an idempotency policy defined during implementation.

Source: [Reviews API — Reply to a review](https://developers.google.com/my-business/content/reviews-api#update-reply).

### Reply moderation states

After the write, read the review again with get/list/search. The documented states are:

| State | Product behavior |
|---|---|
| `PENDING` | Show “Awaiting moderation”; do not show as approved. |
| `APPROVED` | Show that the reply is approved. |
| `REJECTED` | Show that it was rejected and surface the documented `policyViolation` reason when present; allow the owner to revise and explicitly send again. |

The response to `updateReply` alone is insufficient to determine the state.

Source: [Reviews API — Reply to a review](https://developers.google.com/my-business/content/reviews-api#update-reply).

### Quotas and retries

The current official quota table lists **300 QPM** for Reviews API `v1alpha`. It does not list a Reviews API QPD value, so this document does not assume one. Exceeding a limit returns HTTP 429 (or `RESOURCE_EXHAUSTED` for gRPC).

Implementation requirements:

- spread requests evenly rather than bursting;
- use pagination sequentially;
- use exponential backoff with jitter for 429 responses;
- do not retry non-retryable authorization, validation, or moderation responses blindly;
- monitor actual project quota before requesting an increase.

Source: [Quota limits](https://developers.google.com/my-business/content/limits).

### Storage policy and retention

Google's Business Profile API policies permit only limited temporary caching to improve project performance. Stored content must:

- remain stored for **no more than 30 calendar days**;
- be stored securely;
- not be manipulated or aggregated;
- not be used to avoid Google's usage tracking.

This is stricter than merely refreshing a UI cache. Review Hub must not build a permanent Google review archive or an aggregated analytics warehouse from cached review content. Live aggregate ratings/counts should use the documented `getReviewSummary` operation rather than persisted review-row aggregation.

Review Hub's engineering rule is therefore:

- delete or refresh Google content within 30 days, with a shorter operational sync interval chosen later;
- enforce expiry server-side and in the local cache;
- delete cached content when the owner disconnects or requests deletion;
- encrypt backend credentials and restrict cached content by location/user;
- test that expired and disconnected-location content is actually removed.

Sources: [API policies — Content storage](https://developers.google.com/my-business/content/policies#content-storage), [Reviews API — Get review summary](https://developers.google.com/my-business/content/reviews-api#get-review-summary).

## Facebook Page recommendations

### Current Graph API version and the documentation conflict

This review used Meta's **Graph API v26.0** reference.

The [Page Ratings reference](https://developers.facebook.com/docs/graph-api/reference/v26.0/page/ratings/) still has a Reading section for:

```http
GET /v26.0/{page-id}/ratings
```

It returns Recommendation nodes and paging. However, the [Recommendation reference](https://developers.facebook.com/docs/graph-api/reference/v26.0/recommendation/) states:

> This field is deprecated for v22.0 and future versions. Attempting to query an edge or field that returns a recommendation using v22.0 or later will return error code 12.

These statements cannot be treated as a reliable production integration contract. **Current Graph reading is marked Unavailable**, not merely Needs approval. App Review cannot override the deprecation error.

### Required Page token and permissions

The Page Ratings Reading requirements currently state:

- a Page access token requested by a person who can perform `CREATE_CONTENT`, `MANAGE`, or `MODERATE` on the Page; and
- `pages_read_user_content`.

The permissions reference describes `pages_read_user_content` as including ratings in Page user-generated content and lists `pages_show_list` as a dependency. It does not justify requesting unrelated permissions. The endpoint error table also mentions other Page permissions in a generic error, but the Reading requirement remains the specific source used here.

Parent Page tokens cannot read child Pages' recommendations. The reference points to child Page tokens via the documented locations flow; no such request is implemented in Phase 0.

Sources: [Page Ratings — Reading](https://developers.facebook.com/docs/graph-api/reference/v26.0/page/ratings/#Reading), [Permissions reference](https://developers.facebook.com/docs/permissions/reference/pages_read_user_content).

### App Review

For users without a role on the app or its claiming Business, production use requires Meta App Review and Advanced Access. Role-only development use is the exception. Meta also requires Business Verification for Advanced Access and may require data-handling questions or other verification.

The submission should demonstrate Facebook Login, consent, and reading real user-generated content only if that read succeeds in the real-Page test. Do not submit an unavailable ratings feature merely to obtain approval.

Sources: [App Review process](https://developers.facebook.com/docs/app-review), [Permissions reference — Requirements](https://developers.facebook.com/docs/permissions/reference/pages_read_user_content).

### Replying to a recommendation

The current Page Ratings reference says creating, updating, and deleting cannot be performed on that endpoint. The Recommendation reference says the same. No current Graph recommendation-reply operation is documented.

**Status: Unavailable.** Do not invent a POST/PATCH reply endpoint, do not treat a Page comment as a recommendation reply, and do not use scraping or UI automation to post.

### Mandatory real-Page validation

The documentation conflict must be tested with a **real Page controlled by the developer**, not mock responses:

1. Use a Meta app in Development mode and a real user with an app role and the required Page task.
2. Grant only the documented permissions and obtain the Page access token through the supported login flow.
3. In Graph API Explorer, call `GET /v26.0/{page-id}/ratings` without relying on a fabricated field or permalink.
4. Record HTTP status, Graph error code/subcode, and whether Recommendation nodes are returned. Redact reviewer and access-token data from logs.
5. Confirm behavior for both rating-only and text recommendations if they already exist on the real Page. Do not create fake recommendations.
6. Repeat after any Graph version upgrade before changing the capability status.
7. If error 12 or another deprecation response occurs, keep Facebook reading unavailable and enable the manual fallback. Do not attempt to bypass it with an expired Graph version.
8. Do not POST or PATCH a real recommendation to probe for unsupported replies; the current write capability is already documented as unavailable.

**Result at Phase 0 review:** not run. No real Page, Page token, Meta app, or Google-approved project was supplied. The statuses above therefore reflect official documentation, not a live tenant test.

## Universal fallback: copy reply and open the platform

Use this path whenever listing or replying is unavailable, approval is pending, moderation needs manual action, or the owner chooses the platform UI.

1. Keep the owner-authored draft in Review Hub; never auto-send it.
2. On **Copy reply**, copy the exact text to the Android clipboard and show confirmation.
3. On **Open review**, use an official platform surface:
   - For Google, use `reviewReplyUrl` when the official review object supplies it.
   - Otherwise, open the official Business Profile or Facebook Page web surface in the platform app/browser. For Facebook, the owner may need to navigate to Reviews; no unverified direct-review deep link or Graph field is assumed.
4. The owner pastes the copied reply, reads it again in the platform, and taps the platform's own Send control.
5. Review Hub records only that the owner copied/opened the flow, never that the reply was successfully posted unless an official API later confirms it.

This fallback uses no scraping, accessibility-service automation, WebView injection, or automatic clipboard submission. It also works while access requests or App Review are pending.

## Architecture and security decisions for implementation phases

- Repositories expose platform capabilities and explicit `Confirmed`, `Needs approval`, and `Unavailable` states; the UI must not pretend unavailable writes succeeded.
- Google/Meta secrets and refresh tokens stay in Cloud Functions/server-side secret storage, never in Android resources or Firebase client configuration.
- Use official APIs only. Do not scrape review pages.
- Every live reply requires owner reading and an explicit Send tap.
- No review gating, review suppression, fake reviews, or steering only happy customers toward public reviews.
- Google content follows the limited-cache and 30-calendar-day policy; Facebook content retention must be checked against Meta's current platform/data terms before any Facebook cache is added.
- AI, if added later, can draft only. It cannot publish without the same explicit confirmation.
- Add localized strings for approval, unavailable, moderation, copy, open, and manual-send states before enabling live integrations.

## Official sources reviewed

### Google

- [Reviews API v1alpha guide](https://developers.google.com/my-business/content/reviews-api)
- [v4 review-data guide](https://developers.google.com/my-business/content/review-data)
- [Prerequisites and access request](https://developers.google.com/my-business/content/prereqs)
- [OAuth overview](https://developers.google.com/my-business/content/oauth-overview)
- [Quota limits](https://developers.google.com/my-business/content/limits)
- [Business Profile API policies](https://developers.google.com/my-business/content/policies)

### Meta

- [Graph API v26.0 Page Ratings](https://developers.facebook.com/docs/graph-api/reference/v26.0/page/ratings/)
- [Graph API v26.0 Recommendation](https://developers.facebook.com/docs/graph-api/reference/v26.0/recommendation/)
- [Permissions reference](https://developers.facebook.com/docs/permissions/reference/pages_read_user_content)
- [App Review process](https://developers.facebook.com/docs/app-review)

## Phase 0 conclusion

- Google review listing and replying are technically documented but **need approval**, verified-location testing, and acceptance of the `v1alpha` stability risk.
- Facebook recommendation reading is **unavailable for the current documented Graph contract** until a real Page test resolves the documentation conflict. Recommendation replying is unavailable.
- The copy-and-open fallback is confirmed and is required for Facebook and for any unavailable Google path.
- No live credentials, real-Page test, Google approval, or Meta App Review approval is claimed by this phase.
