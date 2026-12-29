# Release checklist

## Before building

1. `main` is green: unit tests, lint, debug and release assembly, Cloud Function tests and
   Firestore rules tests.
2. Version bumped in `app/build.gradle.kts` (`versionCode`, `versionName`).
3. `FIREBASE_ENABLED` and `BILLING_ENABLED` set deliberately for the release you are
   shipping.
4. Function secrets exist: `AI_API_KEY`, `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET`,
   `TOKEN_ENCRYPTION_KEY`, `FACEBOOK_APP_ID`, `FACEBOOK_APP_SECRET`,
   `PLAY_SERVICE_ACCOUNT_JSON`, `GOOGLE_NOTIFICATION_SECRET`.
5. Firestore rules and indexes deployed: `firebase deploy --only firestore`.
6. Store configuration present: Firestore `billing/config` with product ids, tiers and
   trial length.
7. `app/google-services.json` present for the release Firebase project (required once
   `FIREBASE_ENABLED=true`, and mandatory for Crashlytics to receive anything).
8. Privacy policy URL replaced: `accounts_privacy_policy_url` currently points at
   `https://reviewhub.example.com/privacy`; publish `docs/PRIVACY_POLICY.md` and update the
   string before the first production release.

## Build

```bash
# Signing: create keystore.properties (never commit it)
# storeFile=../keystore/release.jks
# storePassword=…
# keyAlias=reviewhub
# keyPassword=…

./gradlew :app:bundleRelease
```

The signed bundle lands at `app/build/outputs/bundle/release/app-release.aab`.

If `keystore.properties` is absent the build produces an unsigned bundle and is suitable for
CI verification only.

## Verify

- [ ] `assembleRelease` succeeds with R8 enabled and no missing-class warnings that matter.
- [ ] Install the bundle on a physical phone (`bundletool build-apks` + `install-apks`).
- [ ] Cold start under 1.5 s on the reference device (Macrobenchmark startup test).
- [ ] Inbox scroll has no dropped frames above the threshold (Macrobenchmark scroll test).
- [ ] Sign in, connect Google, sync a location, draft and post a reply.
- [ ] Push notification opens the exact review.
- [ ] Quiet hours suppress pushes; weekly summary arrives when enabled.
- [ ] Purchase in Play test mode, renew, cancel, and restore on a second device.
- [ ] Delete account removes data and signs out.
- [ ] TalkBack: every interactive control has a label; the inbox reads review, rating and
      source (see `docs/ACCESSIBILITY.md`).
- [ ] Large font (1.3x and 2.0x): no clipped text or overlapping controls.

## Ship

- [ ] Upload the AAB to the Play Console internal track, then promote to testing.
- [ ] Attach release notes.
- [ ] Monitor Crashlytics for 24 hours before a staged rollout.
- [ ] Rollout: 5% → 20% → 50% → 100% with a halt check after each step.


## Performance verification

The `:benchmark` module holds the Macrobenchmark suite. It needs a device or emulator
connected; it is not part of the CI build because it requires hardware.

```bash
# Startup and inbox scroll measurements on the connected device
./gradlew :benchmark:connectedCheck

# Regenerate the Baseline Profile, then copy the generated baseline-prof.txt over
# app/src/main/baseline-prof.txt and commit it.
./gradlew :benchmark:connectedCheck -Pandroid.testInstrumentationRunnerArguments.class=com.reviewhub.benchmark.BaselineProfileGenerator
```

The benchmark module measures the app build variant that matches its own build type; add a
`release` build type (or apply the `androidx.baselineprofile` Gradle plugin) when you want
the numbers to reflect the shipped, R8-minified build.

Targets: cold start under 1.5 s and no `FrameTimingMetric` frame above 16 ms on the
reference device.
