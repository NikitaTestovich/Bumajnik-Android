# Version 1.27 verification

Released December 14, 2026, version code 12. Baseline 1.26 (11). The package remains `com.personalfinance.tracker`. No Room schema or file-format changes. Verification uses JDK 21 on Windows and one API 37 emulator with a separate synthetic data image. No data from a physical device appears in the screenshots.

## Build and regression results

- The final debug APK and instrumentation APK compiled. All 195 JVM tests passed with zero skips, also verified by the CI result parser. The seven Python tests for CI scripts passed.
- Android Lint completed with 0 errors, 25 warnings and 1 hint. Remaining diagnostics include existing unused resources, KTX suggestions, launcher icon and configuration warnings. A previous interrupted analysis was rerun in a separate Gradle process.
- The first complete instrumentation run exposed ten failures, including stale UI selectors, non-UUID fixture IDs, an incorrect Russian decimal separator expectation and a narrow chart overflow. Fixes also cover main-thread navigation after saving, unavailable totals and focus restoration. The long-history test then reproduced a hidden last result after editing. After correction it passed twice in isolation.
- The full rerun discovered 179 scenarios. Raw results were 156 passes, 22 assumption skips and one timeout waiting to leave the welcome screen in the paired-period report journey. The test stopped before its report assertions. A separate rerun is tracked below.
- All six seed/verify invocations of the three process-restart cases passed, with a force-stop between phases. The three unique cases cover Home preferences, the selected Operations tab and expense icon settings.
- Both resource sets have 322 translatable string/plural keys. Key names and format argument signatures match. All quantity variants of the two new plurals include the count. The 11 synthetic screenshot files and links were checked.
- Seed and verify phases of `Upgrade117To120Test` exercised a debug-signed 1.26 → 1.27 update with the biometric preference enabled. The check covered the profile, stored amount, category icon, savings, family import, exchange rate, theme, selected tab, widget layout, icon labels and app-code unlock. This verifies preference retention. A real fingerprint remains a device check.

## Final local reruns · 14 December 2026

- The onboarding test helper now waits for keyboard dismissal and an enabled, visible Continue button before tapping. The previously timed-out report journey passed in isolation and in the completed 39/39 rerun of FinanceTrackerAcceptanceTest and ReportExpenseDetailTest. The interrupted partial rerun is excluded.
- At 320 dp and 200% font scale, the initial screen suite failed an assertion that assumed a single row at every font size. The test now separately verifies the standard row and the large-text order of date, amount and comment. The corrected suite passed 10/10. The earlier 360 dp at 130% and approximately 412 dp at 100% runs passed 9/9 each. The emulator display settings were restored.
- Across the full suite and the targeted runs, 162 of 180 distinct scenarios passed, including the three restart cases, the seeded upgrade and one added layout case. No observed failures remain unresolved. The 18 unexecuted cases require dedicated device credentials or fingerprint automation (14), a different signer (2), or historical 1.1 and 1.15 installations (2). The physical unlock check does not replace those cases.
- Final static branch review found no blocking issues. Only tests and documentation changed after the signed build.

## Screen review

| View | Synthetic data and observations |
| --- | --- |
| [Home RU](screenshots/1.27/home-ru.png) · [Home EN](screenshots/1.27/home-en.png) | 4,967.70 BYN income less 1,858.90 expenses gives +3,108.80 for the month. Spending is 37.4%. With the earlier 5,280.45, lifetime balance is +8,389.25. The last +340.00 has a circled plus. Both signs are checked in every theme. |
| [Operations](screenshots/1.27/operations.png) | Four entries on 30 September total 112.84 BYN. The pinned add button is outside the scrollable history. |
| [Personal report](screenshots/1.27/personal-report.png) · [Category](screenshots/1.27/personal-category.png) | The July–September fixture has 420 personal entries. Income 13,883.10 minus expenses 10,424.70 equals +3,458.40 BYN. Groceries total 982.26 BYN. |
| [Family report](screenshots/1.27/family-report.png) · [Scrolled list](screenshots/1.27/family-category.png) | Three synthetic members. Expenses total 52,642.20 BYN. A 49.31 USD purchase at 3 BYN per USD is displayed as 147.93 BYN. The category name stays visible in the scrolled list. |
| [Settings RU](screenshots/1.27/settings-ru.png) · [Settings EN](screenshots/1.27/settings-en.png) · [Profile RU](screenshots/1.27/profile-ru.png) · [Profile EN](screenshots/1.27/profile-en.png) | Settings shows the installed version locally. The profile separates the saved fields from immediate theme selection. |

Captures show the tested Compose screens in isolation, without the app shell. Home uses a synthetic current month and a previous balance. The reports use three independent CSV fixtures from July to September 2026. Category names, comments and owners may be in Russian on English screens. Use the Android instrumentation argument `journalScreens=true` with `JournalJourneyTest` and `FixtureScreenshotsTest` on a disposable emulator to capture app-private PNGs.

## Signed candidate and device update

The signed release uses version 1.27 (12) with the same application ID and signing certificate as published 1.26 (11). Android build tools verified the APK signature and metadata. The archive has a single entry, `finance-tracker-vc12.apk`, 11,448,777 bytes. Both the original and the entry read back from `Bumajnik-1.27.zip` have SHA-256 `cf316241f6ed8ca48bc150c82c5291e015d072feec939ee1f9bee6f1a1eeab0f`.

On 14 December 2026 the connected test phone was running the published 1.26 binary, verified by SHA-256. Android accepted an in-place installation using `adb install -r` with no uninstall or data reset. The first-install timestamp was unchanged. The installed 1.27 APK digest matched the released APK and MainActivity launched successfully. The tester confirmed fingerprint unlock and retained records and balances. This was a local update. A live update from GitHub remains a post-publication check.

## Release gates

- [Coverage inventory](test-coverage-matrix.md). Complete remaining device checks and review accessibility with TalkBack. Automated semantics tests alone cannot establish spoken output.

## Publication checks · 14 December 2026

- All three jobs (build-and-test, windows-biometric-driver and android-smoke) passed on [PR #12, ccbaa9ec098160ae559ae69b81f12a58e3ceeb47](https://github.com/NikitaTestovich/Bumajnik-Android/actions/runs/49318322694) and [main, 8bc6bbfba449e0c4ed5e89e0c54a34fee42fc73d](https://github.com/NikitaTestovich/Bumajnik-Android/actions/runs/49321248287).
- The latest release page redirected to [v1.27](https://github.com/NikitaTestovich/Bumajnik-Android/releases/tag/v1.27). The tag matched the main commit above. The [public APK](https://github.com/NikitaTestovich/Bumajnik-Android/releases/download/v1.27/finance-tracker-vc12.apk) matched the tested build in byte length and SHA-256.
- The compiled release selector accepted the published asset metadata supplied locally for version code 11 and returned no update for 12. GitHub API rate limiting prevented live API verification. Checking and installing the update through the app remains unverified.
