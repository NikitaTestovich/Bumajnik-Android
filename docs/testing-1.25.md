# Version 1.25 verification

Status: published December 2, 2026. The final signed APK passed a direct 1.24 → 1.25 upgrade on the emulator and an in-place update from the earlier 1.25 candidate on the test phone. The owner also confirmed a successful 1.25 update on their primary phone.

- Debug APK and instrumentation APK built with Java 21 and Android SDK 37.
- JVM suite: 184 passed, zero failures or skips. This includes ring handling for fractional, zero, out-of-range and non-finite shares.
- Android Lint completed successfully. The report lists 21 warnings and one hint, with zero errors.
- Added a Compose regression test for category disclosure state and details with the new ring present. The isolated instrumentation bundle compiled. MIUI rejected both isolated package installation attempts with INSTALL_FAILED_USER_RESTRICTED. This was an early candidate limitation. Subsequent emulator and physical-device results are recorded below.
- Before release: check Home, Operations, personal and family reports across the existing themes with demo data and enlarged text. Record skipped tests and device limitations and complete the available suite.

- 2026-12-02: the owner-signed 1.25 APK (version code 10, SHA-256 267DFEDE1D9E303C76DC056AC07A9E61BB6979422AD17359E774C4A965EB04D7) matched the installed 1.24 certificate. In-place installation succeeded on the Xiaomi test phone. Home opened and retained the previous demo balance of +4533.40 BYN. The APK in the root 1.25 ZIP matched the installed build.
- 2026-12-02 manual demo check on the Xiaomi phone: personal CSV restore added 34 fictional transactions for October–December. On Home for December, income 4967.70 BYN less expenses 1858.90 BYN equalled +3108.80 BYN. The personal report showed the balance before the comparison bars, a seven-category ring, and two expandable housing entries totalling 990.60 BYN. Family CSV import added 12 demo entries and showed a combined balance of +5222.47 BYN. Screenshots are kept in the local design folder. This manually exercised the test phone theme and does not replace the instrumented suite or all-theme visual checks.

## Follow-up: icons and theme accents

- Debug APK SHA-256: A97318250A36754DFF273E61ADB9146CF91AD3F6EE1EF2FE2B1C1A38BEDE6E65. Debug APK and instrumentation APK built. There were 185 passing JVM tests, with no failures or skips. This includes the contrast and background separation test for all seven balance accents. Android Lint reported no errors, 21 warnings and one hint.
- One Android Studio Pixel 7 emulator (API 37.0) displayed 34 personal and 12 family demo records. Thirteen 1080 × 2400 screenshots include Home in all seven themes, Operations, search and filter, personal comparison and expanded categories, and family totals and categories. The local gallery is `.superpowers/designs/review-1.25-icons/index.html`.
- The owner-signed 1.25 icon follow-up (version code 10, SHA-256 732C2FE3F41D819902A30A370ECDD9237F3E437A38948DF77A690C22DF301645) contains the new vector resources and verifies against the certificate of the prior APK installed on the test phone. The root ZIP was refreshed and its APK digest matches this build. The same binary subsequently upgraded the test phone in place and the installed APK digest matched.
- Final targeted Android run: 19 passed on the same Pixel 7 emulator. The scenarios cover operation selection and editing entry points, narrow report layouts, disclosure, report details, bottom navigation, search and its category picker, exchange rates, calendar access and manual input, and personal and family report summaries. A subsequent unfiltered run and focused rerun are recorded below.
- 2026-12-02 phone smoke test for the signed icon follow-up: the test Xiaomi upgraded in place from the prior 1.25 APK with the same version code. The app opened and retained the personal monthly balance (+3108.80 BYN), all-time balance (+12922.65 BYN) and family balance (+5222.47 BYN). Search opened, the Groceries filter returned the matching entry and excluded unrelated records, and the personal report displayed 1858.90 BYN in expenses and expanded both seeded housing entries. No app data was cleared. Five phone screenshots are kept in the local design folder.

- Unfiltered Android suite on the same Pixel 7 emulator: 157 discovered, with 134 passes, 22 unmet assumptions and one failed assertion. The assertion looked for the retired combined Home text instead of separate labels and amounts. Updating the test selector to check the four visible values inside the balance card made the focused rerun pass on the unchanged APK. Reconciled across both runs: 135 passing and 22 skipped. The skips cover PIN and fingerprint prerequisites, process-restart seeds, and historical or cross-signer upgrade scenarios. The exact signed APK was verified separately through an in-place phone update as above.
- Fresh JVM rerun: 185 passed, zero failures or skips. Android Lint also passed. Logs and phone screenshots are kept in the local design folder.

## Follow-up: Settings and screenshot protection

- Debug APK, Android test APK, 185 JVM tests with zero failures or skips, and Lint with zero errors completed. The nine targeted Android tests passed on the existing Pixel 7 emulator. They cover Settings navigation and order, Profile and currency, theme recreation, the preference default, and toggling with the app code either enabled or disabled.
- A real Android capture of the protected app on the emulator produced a black app area. Switching off made the same screen readable. The local gallery contains seven captures of the new settings in two themes and the capture result.
- The owner-signed Settings APK (version code 10, SHA-256 0D3338C3C8885AB8F509603B144D5E7B74CDE9D6F34CAE7D1CB6F018F0843560) matched the prior signing certificate, installed in place on the Xiaomi test phone and matched the APK in the refreshed root ZIP. Previous demo balances remained +3108.80 BYN for the month and +12922.65 BYN overall. Profile remained in Russian with BYN, and the currency dropdown displayed four named choices. On the phone, system capture returned no image with protection on, returned a valid PNG when off, and returned no image again after re-enabling protection and restarting. The phone was left protected.

- Latest full Android run on the Pixel 7 emulator: 161 scenarios discovered, 139 passed, 22 skipped by test assumptions and zero failures. The skipped scenarios need real PIN or fingerprint setup, restart phases, or historical and cross-signer build fixtures. The focused Settings coverage passed in both the targeted run and the full run.
- Manual Android check at 160% font scale: all four bottom tab labels were visible and vertically centered, and the anchored currency picker opened successfully. The emulator's original font scale was restored.

## Published release

- [GitHub release v1.25](https://github.com/NikitaTestovich/Bumajnik-Android/releases/tag/v1.25) is marked Latest. GitHub lists the same SHA-256 for finance-tracker-vc10.apk as the verified local release APK.
- [GitHub Actions](https://github.com/NikitaTestovich/Bumajnik-Android/actions/runs/46961238648) passed all three jobs for [PR #8](https://github.com/NikitaTestovich/Bumajnik-Android/pull/8), merged as bc8e8d7.
- The APK matching the published v1.24 checksum was seeded with 34 fictional transactions on the Pixel 7 emulator. The final signed v1.25 APK installed in place. Monthly +3108.80 BYN and all-time +8389.25 BYN balances remained. Settings opened, and screenshot protection defaulted to on.
- The owner reported that the update worked on their primary phone. The update path on that phone was not independently observed.
