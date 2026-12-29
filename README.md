# Review Hub

Review Hub is a mobile dashboard that helps local-shop owners triage reviews and save replies quickly.

## Phase 0: feasibility and setup

The current official Google and Meta capability review, including access approvals, quotas, moderation, storage rules, the Graph API deprecation conflict, and the copy-and-open fallback, is documented in [`docs/feasibility.md`](docs/feasibility.md).

The project already uses the required multi-module structure and a Gradle version catalog. CI runs unit tests and lint for both debug and release variants and assembles both APK variants.

## Current app: demo-only mobile dashboard

This phase implements a working, offline Android demo. It does **not** connect to Google, Firebase, or a production backend.

### Included

- Kotlin, Jetpack Compose, Material 3, MVVM with immutable UI state and one-way events
- Hilt, Navigation Compose, coroutines/Flow, Room, DataStore, and Coil
- A responsive one-handed dashboard with:
  - average rating and unanswered low-rating counts
  - triage ordering that puts unanswered one- and two-star reviews first
  - All, Needs attention, and Low ratings filters persisted in DataStore
  - loading, error/retry, empty, and missing-review states
- Review details with editable owner replies
- A persistent bottom action that is disabled until the draft contains text
- A strict manual-confirmation boundary: only tapping **Send reply** or **Update reply** invokes `ReviewRepository.saveReply`
- Local Room persistence for demo reviews and owner-entered replies
- Localized string resources and accessibility labels

The demo reviews are fictional sample content. They are not presented as real customer reviews, and there is no review-gating or review-invite flow.

## Modules

| Module | Responsibility |
|---|---|
| `app` | Application graph, single activity, and Navigation Compose host |
| `core:designsystem` | Material 3 theme and reusable review, rating, summary, and feedback components |
| `core:domain` | Platform-independent review models, filtering, and repository contract |
| `core:data` | Room, DataStore, demo seeding, mappers, and Hilt repository binding |
| `feature:dashboard` | Dashboard state, events, ViewModel, and Compose screen |
| `feature:reviewdetail` | Review detail, editable draft, explicit send action, and ViewModel |

The UI reads review streams from the repository, which is backed by Room. The UI never talks to Room or DataStore directly.

## Build and test

Requirements:

- JDK 17
- Android SDK platform **37.2**
- Android SDK Build Tools **36.0.0**
- Gradle **9.9.4** through the included wrapper

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug
```

To install a built debug APK on a connected device or emulator:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The repository also includes `.github/workflows/android.yml`, which installs the required SDK and runs unit tests, lint, and debug assembly on every pull request and push to `main`.

### Toolchain

| Component | Version | Reason |
|---|---:|---|
| AGP | 9.5.3 | Supports API 37 and built-in Kotlin |
| Gradle | 9.9.4 | Compatible with AGP 9.5 |
| Kotlin | 2.4.21 | Latest compatible with Hilt 2.61; Kotlin 2.5 metadata is not yet supported by Hilt |
| Compose BOM | 2026.12.00 | Current stable Compose 1.13 / Material 3 1.5 |
| Lifecycle | 2.11.1 | Current stable |
| Navigation Compose | 2.10.2 | Current stable |
| Room | 2.8.5 | Current stable |
| DataStore | 1.3.0 | Current stable |
| Coil | 3.7.0 | Current stable |
| Hilt | 2.61 | Current stable |
| KSP | 2.3.16 | Current stable |

Compile SDK is **37.2**, target SDK is **36**, and minimum SDK is **26**. The compile SDK exceeds Compose 1.13's 37.1 requirement while retaining the requested API 36 target.

## Deliberately deferred to later phases

- Firebase Auth, Firestore, Cloud Functions, Cloud Messaging, and App Check
- Owner/location sign-in and multi-location selection
- Google Business Profile OAuth and review synchronization
- Retrofit/Ktor and WorkManager synchronization
- AI-assisted drafting
- Push notifications, subscriptions, billing, and release signing
- Production backup/data-deletion policy and encrypted local storage
- Instrumented tests, device performance testing, and accessibility audit on hardware

No unofficial endpoint, invented Google field, scraping, API key, refresh token, or AI key is present.

### Google API documentation checked

The official [Business Profile Reviews API v1alpha guide](https://developers.google.com/my-business/content/reviews-api) and the official [v4 review-data guide](https://developers.google.com/my-business/content/review-data) were checked while defining the phase boundary. The newer Reviews API is explicitly labeled **v1alpha**, so its use in a live integration must be an explicit compatibility decision rather than an assumption. No Google request is made by this demo.

When Google review caching is added, the synchronization layer must delete or refresh cached Google content at least every 30 days. This phase contains no cached Google content.
