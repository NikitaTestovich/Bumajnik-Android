# Version 1.25 verification

Status: candidate in development. The signed 1.24 → 1.25 update passed on the test phone. Complete Android verification remains pending.

- Debug APK and instrumentation APK built with Java 21 and Android SDK 37.
- JVM suite: 184 passed, zero failures or skips. This includes ring handling for fractional, zero, out-of-range and non-finite shares.
- Android Lint completed successfully. The report lists 21 warnings and one hint, with zero errors.
- Added a Compose regression test for category disclosure state and details with the new ring present. The isolated instrumentation bundle compiled. MIUI rejected both isolated package installation attempts with INSTALL_FAILED_USER_RESTRICTED. Device tests are pending.
- Before release: check Home, Operations, personal and family reports across the existing themes with demo data and enlarged text. Record skipped tests and device limitations and complete the available suite.

- 2026-12-02: the owner-signed 1.25 APK (version code 10, SHA-256 267DFEDE1D9E303C76DC056AC07A9E61BB6979422AD17359E774C4A965EB04D7) matched the installed 1.24 certificate. In-place installation succeeded on the Xiaomi test phone. Home opened and retained the previous demo balance of +4533.40 BYN. The APK in the root 1.25 ZIP matched the installed build.
- 2026-12-02 manual demo check on the Xiaomi phone: personal CSV restore added 34 fictional transactions for October–December. On Home for December, income 4967.70 BYN less expenses 1858.90 BYN equalled +3108.80 BYN. The personal report showed the balance before the comparison bars, a seven-category ring, and two expandable housing entries totalling 990.60 BYN. Family CSV import added 12 demo entries and showed a combined balance of +5222.47 BYN. Screenshots are kept in the local design folder. This manually exercised the test phone theme and does not replace the instrumented suite or all-theme visual checks.

## Follow-up: icons and theme accents

- Debug APK SHA-256: A97318250A36754DFF273E61ADB9146CF91AD3F6EE1EF2FE2B1C1A38BEDE6E65. Debug APK and instrumentation APK built. There were 185 passing JVM tests, with no failures or skips. This includes the contrast and background separation test for all seven balance accents. Android Lint reported no errors, 21 warnings and one hint.
- One Android Studio Pixel 7 emulator (API 37.0) displayed 34 personal and 12 family demo records. Thirteen 1080 × 2400 screenshots include Home in all seven themes, Operations, search and filter, personal comparison and expanded categories, and family totals and categories. The local gallery is `.superpowers/designs/review-1.25-icons/index.html`.
- The earlier signed 1.25 APK and phone upgrade above precede the icon follow-up. Sign the current release and verify the resulting in-place update before distributing it.
- Final targeted Android run: 19 passed on the same Pixel 7 emulator. The scenarios cover operation selection and editing entry points, narrow report layouts, disclosure, report details, bottom navigation, search and its category picker, exchange rates, calendar access and manual input, and personal and family report summaries. The full instrumented suite remains pending before release.
