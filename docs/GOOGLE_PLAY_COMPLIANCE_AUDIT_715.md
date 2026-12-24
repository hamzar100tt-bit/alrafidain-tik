# Google Play compliance audit — Build 715 preview

Base: official tag `android-release-715`
Preview branch: `preview/google-play-compliance-715-20261224`

This branch is isolated from the official release. No production release or official tag is changed by this audit.

## Confirmed source findings

- Android module currently declares `compileSdk = 35` and `targetSdk = 35`. Before a Play submission in 2026, verify the then-current Play target API deadline and upgrade the Android Gradle Plugin/SDK toolchain together. Do not change targetSdk alone without a successful build and device regression tests.
- Manifest previously enabled Android app backup. Preview now sets `android:allowBackup="false"` as a safer default pending a review of what user data should be backed up.
- Manifest declares `REQUEST_INSTALL_PACKAGES`. `AppUpdater.kt` downloads APKs from GitHub and launches Android's package installer, requesting permission to install unknown apps. This is a Play-distribution blocker unless the app qualifies under Google's narrow installer/update policy. Implement a Play-specific update path (Play In-App Updates / Play Store) and retain external APK updating only in a separate non-Play distribution build.
- The live-room report dialog explicitly says report submission is not connected to administration. This is a confirmed user-generated-content moderation gap.
- Video feed currently exposes share, like, comment, privacy and owner-delete actions; source scan did not establish a functioning report-video/report-account or user-block flow.
- Repository scan did not establish an in-app account deletion workflow or a public web deletion-request page. Verify both before submission.
- Native source contains private-room entry purchases using diamonds and separate virtual game wallets / football prediction tickets. Review all flows against Play Billing, Real-Money Gambling, contests, and local-law requirements. Virtual/non-cash wording alone does not decide policy eligibility.
- The app needs a current public privacy policy, accurate Play Data safety declaration, content-rating questionnaire, target-audience declaration, ads declaration (if applicable), and store listing disclosures. These are Console/account items and cannot be verified from source code alone.

## Changes made in this preview

- `android:allowBackup` changed from `true` to `false` in the Android manifest.

## Work remaining — do not claim Play-ready until complete

1. Upgrade AGP/Gradle/compileSdk/targetSdk as a tested set to the API required by Google Play at submission time; build, inspect merged manifest and test Android 10+ devices.
2. Split Play distribution from external APK distribution. Remove the unknown-app installer permission from the Play artifact and use Play's update mechanism there.
3. Implement and test report-video, report-account, report-live-room, block-user, moderator queue, and documented enforcement/appeal paths. Reports must reach a real backend queue; a dialog alone is not sufficient.
4. Implement account deletion in-app and a public web deletion request route; ensure deletion cascades or clearly disclose retained records required for legal/security reasons.
5. Audit wallet/diamonds, private-room entry, gifts, virtual games and football predictions against Play Billing and gambling/contest policy. Disable any ineligible real-money or prize mechanics in the Play build.
6. Publish privacy policy and complete accurate Data safety / content rating / target audience / ads declarations in Play Console.
7. Verify permissions are runtime-requested only when needed; review camera, microphone, media access, notifications, install packages and backup behavior.
8. Run automated tests, signed APK/AAB checks, Play pre-launch report, and manual moderation/account-deletion/payment tests.

## Safety rules for this branch

- Do not push changes to `main`, `release/715-full-integrated`, or official tags.
- Do not publish a GitHub official release or Play Store update.
- Do not alter package ID, signing key, user IDs, wallet balances, or production database state.
- Keep every change in this preview branch until the owner approves a separate release.
