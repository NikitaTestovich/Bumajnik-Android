# Version 1.25 verification

Status: candidate in development. Release signing, the signed 1.24 → 1.25 update and complete Android verification remain pending.

- Debug APK and instrumentation APK built with Java 21 and Android SDK 37.
- JVM suite: 184 passed, zero failures or skips. This includes ring handling for fractional, zero, out-of-range and non-finite shares.
- Android Lint completed successfully. The report lists 21 warnings and one hint, with zero errors.
- Added a Compose regression test for category disclosure state and details with the new ring present. The isolated instrumentation bundle compiled. MIUI rejected both isolated package installation attempts with INSTALL_FAILED_USER_RESTRICTED. Device tests are pending.
- Before release: check Home, Operations, personal and family reports across the existing themes with demo data and enlarged text. Record skipped tests and device limitations, complete the available suite and verify that a release signed with the owner key upgrades version 1.24 in place with its records retained.
