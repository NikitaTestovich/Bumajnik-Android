# Version 1.26 verification

[Bumajnik 1.26](https://github.com/NikitaTestovich/Bumajnik-Android/releases/tag/v1.26) was released on December 13, 2026 (version code 11). The upgrade baseline was the published 1.25 (code 10). Local builds used Windows and JDK 21.

## Changes evaluated

| Component | 1.25 | 1.26 |
| --- | --- | --- |
| Room runtime and compiler | 2.8.1 | 2.8.5 |
| Core | 1.17.0 | 1.19.1 |
| Activity Compose | 1.11.0 | 1.13.0 |
| AppCompat | 1.7.1 | 1.8.0 |
| Lifecycle | 2.9.4 | 2.11.1 |
| Biometric | 1.1.0 | 1.4.0 |
| Navigation Compose | 2.9.5 | 2.10.2 |
| Compose BOM | 2025.09.00 | 2026.12.00 |
| Compose UI / Material 3 | 1.9.1 / 1.3.2 | 1.13.1 / 1.5.0 |
| Kotlin Compose plugin / KSP | 2.2.21 / 2.3.6 | 2.5.0 / 2.3.15 |
| Android Gradle plugin / Gradle | 9.4.0 / 9.8.2 | 9.5.3 / 9.9.4 |
| Compile SDK | 37.0 | 37.1 |

The app targets API 37 and retains minimum API 26, database schema 3 and the existing application ID. Room KTX was redundant. Core and Lifecycle now use the base artifacts directly. The Compose BOM controls the Compose test libraries. AndroidX Test Runner, AndroidX Test JUnit, Espresso and JUnit 4 retain their stable versions.

## Issues found during migration

- A temporary Windows file lock on classes.jar interrupted the first Room build. A fresh Gradle process passed the isolated Room build and 185 JVM tests.
- Six Compose artifacts require SDK 37.1. SDK 37.0 failed checkDebugAarMetadata. The app and both PR jobs now compile with 37.1.
- Material 3 required an explicit menu anchor type and a new dropdown extension import. Both the currency and expense category pickers now use a non-editable primary anchor.
- Nine Compose Lint errors involved configuration-sensitive text in personal and family reports. The screens now read LocalResources or stringResource. No Lint rules were disabled.
- A stalled emulator install was cancelled before it committed. Restarting the same AVD retained the seeded baseline. The next install used adb install --no-streaming -r.
- In the first instrumented run, 137 tests passed, 22 skipped and 2 migration tests failed. The new KSP setup did not put Room's compiler on the Android test processor classpath. Explicit `kspAndroidTest` generated both legacy test databases. Both migration tests passed on a focused rerun. The application APK digest stayed the same.

## Local checks

- Built 1.25 debug and instrumentation APKs from the baseline before editing. The original JVM suite passed.
- Built both 1.26 debug APKs with normal dependency verification and locked versions. JVM tests passed 185/185 with no skips. Android Lint reported 0 errors, 23 warnings and 1 hint. The seven Python tests for the CI result parser and biometric driver passed.
- Gradle resolved releaseRuntimeClasspath and the release KSP processor offline. Verified the Gradle distribution and wrapper JAR against published SHA-256 values. Included the Linux AAPT2 hash for CI. Verification metadata records observed downloads and does not establish independent provenance for every dependency.
- On API 37, ran Upgrade117To120Test in seed mode with the 1.25 debug APK, installed 1.26 over it with the same debug signer and ran verify mode using the new instrumentation APK. Both phases passed. Assertions cover the profile, transaction amount, category icon, savings, imported family owner, exchange rate, theme, selected tab, Home layout, icon labels and app code. The optional biometric flag was false.
- Repeated the upgrade with `upgradeBiometric=true`. The app retained the enabled preference and accepted its app code after the update and again after force-stop. This emulator check covers preference persistence. The physical fingerprint test is recorded below.
- Ran the seed and verify phases of HomeProcessRestartTest, OperationsProcessRestartTest and CategoryIconProcessRestartTest with a force-stop between phases. All six phase invocations passed.
- Checked the profile currency picker through locale recreation, creation and selection of an expense category, report and family drill-down, CSV exchange and encrypted backup. Reviewed five emulator captures from the synthetic three-month dataset. Fixture text includes Russian data in an English device locale.
- After the KSP correction, repeated `:app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest :app:lintDebug --no-daemon --offline` with the checked-in dependency policy. All tasks succeeded. The debug app SHA-256 was `27d3f14de6398512d8696a85eddaef37d65998365275555d95c4b9efa9efd5ef`.

## Final Android run

On one API 37 emulator, AndroidJUnitRunner discovered 161 scenarios. The raw status codes show 139 passes, 22 assumption skips and zero failures. Both database migrations passed in the full rerun. Four skipped scenarios passed when invoked explicitly (three process restarts and the seeded upgrade), bringing the total to 143 distinct passes.

The remaining 18 scenarios comprise 14 checks requiring a configured device credential, enrolled fingerprint or external prompt driver, two cross-signer scenarios and two historical upgrade fixtures. The 1.25 → 1.26 upgrade covers the current data and biometric preference path. The historical tests have their own version-specific assertions.

## Upgrade decision

The full candidate passed local build and regression checks within the coverage above. The Room-only checkpoint passed 185 JVM tests and compiled the Android tests. It did not receive a separate complete device run. A partial candidate with a previous Compose BOM or older build tools would require its own dependency resolution and regression tests.

## Signed phone upgrade

On December 13, 2026, the signed 1.26 release APK (code 11) passed Android signature verification. Its signer matched the signed 1.25 release. The Xiaomi test phone had the exact published 1.25 APK before the update. Installation with retention enabled succeeded and the original installation timestamp was preserved. The installed 1.26 APK, local candidate and APK inside the ZIP all matched SHA-256 aaee4608203503a756ecc13beb43189b259cb555db68b8dd7c6ba3a91dbb330f. MainActivity started successfully from a cold process. After configuring biometric login on 1.26, the owner confirmed that opening the app automatically prompted for a fingerprint and a valid fingerprint unlocked the app. Previously entered data remained visible in reports and monthly totals. The device check covers entry after setup. Retention of a previously enabled biometric preference was tested separately on the emulator.

## Release verification

All three checks on [PR #10](https://github.com/NikitaTestovich/Bumajnik-Android/pull/10) passed (`build-and-test`, `windows-biometric-driver`, `android-smoke`). The merge commit `db20641` and the PR head `2f3aba7` have identical Git trees. The workflow ran on the PR only. The release tag `v1.26` points to `db20641`.

GitHub marked the release as Latest. An anonymous download of `finance-tracker-vc11.apk` returned 11,366,533 bytes. Its SHA-256 matched the signed phone build and the digest displayed by GitHub. The GitHub API rate limit prevented a separate check of the updater's latest-release response from the verification host. The phone test used a local signed APK.

## Toolchain compatibility

The [Kotlin compatibility table](https://kotlinlang.org/docs/gradle-configure-project.html) lists Gradle 9.8.1 and AGP 9.4.1 as the highest fully supported versions for Kotlin 2.5.0. Version 1.26 uses Gradle 9.9.4 and AGP 9.5.3. Local Windows and GitHub Linux checks passed with this combination. The device-specific and historical test limitations above still apply.
