# Test coverage inventory for version 1.27

The table below tracks changed flows. The original feature inventory follows as a historical baseline. Execution status, environment constraints and remaining checks are recorded in [the 1.27 report](testing-1.27.md).

| Behavior | Automated coverage |
| --- | --- |
| Monthly share, zero income, excess, signed latest entries, theme colors and localization | HomeJournal127Test, HomeJournal127UiTest, JournalJourneyTest, HomeAllTimeTest |
| Filtered day totals, grouped amounts, multiple currencies and tab selection | OperationDayTest, OperationSearchTest, OperationsSelectionTest, OperationsTabAccessibilityTest |
| Repeated saves, recovery after failure, edit, deletion and overflow | TransactionSaveConcurrencyTest, FinanceTrackerAcceptanceTest, CategoryAcceptanceTest, IncomeCommentAcceptanceTest |
| Period validation, focus, restoration and export | PeriodFieldsTest, ReportsViewModelTest, ReportExportRecreationTest |
| Personal and family categories, preview thresholds, long lists and layout | CategoryDrilldownTest, ReportExpenseDetailTest, ResponsiveChartTest, FixtureScreenshotsTest |
| Settings, version, name validation, language, theme, draft and navigation | ProfileSectionsTest, ThemeRealScreensTest, ReleaseThemeJourneyTest |
| Data and preferences after upgrade or restart | Upgrade117To120Test in seed/verify mode, HomeProcessRestartTest, CategoryIconProcessRestartTest, OperationsProcessRestartTest |
| CI dispatch | Compare PR and main jobs in android-pr.yml. Verify both run URLs and commit SHAs on GitHub after publication of the branch and merge. |

## Baseline inventory for version 1.24

This inventory maps the principal functions in the product specification to existing automated tests and records known limits; it is not a claim that all combinations or devices are tested. Unit tests run in the PR workflow. The PR workflow runs a three-class Android smoke suite; the full Android suite and special scenarios are recorded separately in `testing-1.24.md`.

| Behavior | Existing automated checks | Level | Known limitation / follow-up |
| --- | --- | --- | --- |
| Welcome, locale and profile setup | `WelcomeViewModelTest#resolvesRussianAndEnglishDeviceLocalesAndFallsBackToEnglish`, `#trimsNameAndPersistsProfileAndDefaultCategoriesOnce`, `#rejectsBlankNamesAndUnsupportedCurrencyWithoutSaving` | JVM | UI: `FinanceTrackerAcceptanceTest#onboardingPersistsProfileAndBottomNavigationOpensEveryDestination` and `#profileSavesNameCurrencyAndBothLanguagesAcrossRecreation` passed in the 1.24 Android run. |
| Home layout | `HomeLayoutTest#defaultsAndMissingBlocksPreserveChoices`, `#movePreservesVisibilityAndClampsBoundaries`, `#allHiddenRemainsHiddenAndResetRestoresDefaults`, `#explicitlyHiddenExpensesAndSavedOrderSurviveNormalization` | JVM | UI drag and persistence passed in `HomeCustomizationTest#dragCancelArrowsVisibilityAndPersistence`; process restart was verified separately in 1.24. |
| Amount calculator | `AmountCalculatorTest#calculatesPrecedenceAndDecimalSeparators`, `#rejectsInvalidUnsafeAndNonPositiveResults` | JVM | `FinanceTrackerAcceptanceTest#calculatorAppliesToIncomeAndCancellationPreservesExpenseAmount` now also applies a calculated expense and verifies the saved amount; the targeted emulator run passed. Operation-specific large text remains a separate limitation. |
| App lock policy | `AppLockPolicyTest#fiveFailuresStartThirtySecondDelayAndExpiredDelayResetsCount`, `#persistedDelayIsBoundedWhenWallClockMovesBackward`, `#locksAfterTimeoutOrScreenOffButAllowsShortPickerRoundTrip` | JVM | Real biometrics and system credential prompts require separate device/emulator tests. |
| Update validation | `UpdateValidationTest#updateMustBeNewerAndMatchIdentitySignatureAndDigest` | JVM | Signed download and upgrade are separate physical-device checks. |
| Period totals and conversions | `SummaryServiceTest#aggregatesBaseCurrencyIncomeExpensesAndBalance`, `#convertsMultipleForeignCurrenciesUsingRatesToBase`, `#refusesToShowTotalsWhenForeignCurrencyRateIsMissing` | JVM | `FinanceTrackerAcceptanceTest#homeRequestsRateForHistoricalCurrencyAndRecalculatesOverallBalance` and `#reportWithMissingRatesHidesChartsAndKeepsRatePrompt` passed; signed-upgrade limits are in `testing-1.24.md`. |
| Search by comment, date and amount; category filter | `OperationSearchTest#matchesCommentDateAndDecimalComma`, `#categoryAndQueryAreCombined`, `#commentSearchPreservesCommaWhileAmountAcceptsDecimalComma` | JVM | `FinanceTrackerAcceptanceTest#searchFiltersIncomeAndExpenseCommentsAndAmountsOnOperationsScreen` passed separately and in the Android run; the final strengthened assertion passed separately. |
| Transaction form validation and editing | `TransactionFormViewModelTest#expenseCannotBeSavedWithoutCategory`, `#incomeCanBeSavedWithoutCategory`, `#editingKeepsTheExistingTransactionId`, `#deleteOnlyOccursAfterConfirmation` | JVM | `FinanceTrackerAcceptanceTest#incomeCanBeCreatedEditedAndDeletedOnlyAfterConfirmation` and `#expenseRequiresCategoryAndSavesSelectedCategory` passed on emulator; expense history edits are covered by `CategoryAcceptanceTest#renameIconArchiveAndEditHistoricalExpense`. |
| Expense categories | `CategoryManagementTest#renameAndArchiveRetainIdentityAndRejectInvalidNames`, `#duplicateActiveNameIsRejectedAfterNormalization`, `#iconRegistryHasThirtyStableKeysAndFallback` | JVM | `CategoryAcceptanceTest#renameIconArchiveAndEditHistoricalExpense` passed in the 1.24 Android run. |
| CSV compatibility | `FinanceCsvCodecTest#encodeUsesExactHeaderAndKeepsStableIdsAndCurrencies`, `#roundTripPreservesQuotesCommasAndRussianText`, `#importsLegacyIsoDate`, `#malformedQuotePlacementRejectsTheWholeFile` | JVM | `FinanceTrackerAcceptanceTest#reportExportWritesAValidCsvToTheSelectedDocument` and `#familyThreeMonthCsvUsesRealSystemDocumentPicker` passed on emulator; see the separate backup tests below. |
| Spreadsheet export | `SpreadsheetReportCodecTest#spreadsheetStoresFormulaLikeTextLiterallyAndAmountsAsNumbers`, `#largeAmountsRemainExactTextWhileFifteenDigitAmountsRemainNumeric` | JVM | Coverage of actual spreadsheet apps is separate; Microsoft Excel remains unverified. |
| Savings forecast | `GoalForecastServiceTest#averagesThreeCompletedMonths`, `#accountsForAlreadySavedAmountAndReportsGoalReached`, `#zeroOrNegativeAverageSurplusHasNoFinishEstimate` | JVM | `FinanceTrackerAcceptanceTest#goalShowsEmptyStateThenPersistsProgressWithoutInventingForecast` passed; the goal values were retained in the signed 1.23-to-1.24 emulator update. |
| Expanding a category | `CategoryDrilldownTest#tappingCategoryOpensAndClosesDetails` | Android UI | This checks the reusable control with synthetic details; it does not alone test the complete reports screen. |
| Family CSV import | `FamilyImportManagerTest#malformedFileIsRejectedWithoutWritingAnyRows`, `#repeatedRecordIdsAreReportedAsDuplicatesAndWrittenOnce`, `#appliesOneSuppliedRatePerSourceCurrencyAndPersistsItsBase` | JVM | `FinanceTrackerAcceptanceTest#familyThreeMonthCsvUsesRealSystemDocumentPicker` and `#familyThreeMonthFixtureImportsAndSkipsDuplicates` passed in the 1.24 Android run. |
| Encrypted backup envelope | `EncryptedBackupTest#encryptedRoundTripAndWrongPassword`, `#randomSaltAndNonceProduceDifferentFiles`, `#damagedHeaderCiphertextAndTagAreRejected` | JVM | `FinanceTrackerAcceptanceTest#fullBackupUiRejectsCorruptionAndRestoresOnlyAfterConfirmation` passed on emulator; legacy and cross-device scenarios require separate evidence. |
| Existing database migration | `MigrationTest#populatedVersionTwoPreservesValuesAndBackfillsMetadata`, `#migrationBackfillsTheProfileCurrencyForExistingFamilyRows` | Android | Does not establish every future migration or signed APK upgrade. |
| Personal report expense details | `ReportExpenseDetailTest#dateAndAmountShareRowWithCommentBelow`, `#blankCommentIsNotDisplayedAndOriginalCurrencyRemainsVisible` | Android UI | `ReportExpenseDetailTest#longCommentWrapsBeforeDividerOnNarrowLargeTextScreen` passed on API 37; full-report integration and a wider device matrix remain separate. |
| Comparison chart at narrow width | `ResponsiveChartTest#allFamilyValuesFitWithoutHorizontalScrolling` | Android UI | `ResponsiveChartTest#longValuesAndRussianAndEnglishLabelsStayWithinNarrowWidth` passed at 200 dp and 1.6 font scale; it checks semantic bounds with labels in both languages, not full visual rendering or locale changes. |
| Forest palette | `ThemeSurfaceTest#forest theme uses fresh conifer surfaces and ink`, `#every theme has readable normal text and semantic errors on every used surface` | JVM | Forest reports were visually inspected on one Android 13 phone; contrast and layout across all physical devices remain unverified. |

The inventory below maps additional tests, but is not a complete audit of every behavior and failure case. A high line-coverage percentage cannot replace this review.

## Additional Android test inventory for 1.24

These references identify test scenarios; see `testing-1.24.md` for execution results and device limitations. They do not establish complete coverage.

| Behavior | Android test evidence in the source |
| --- | --- |
| Onboarding and navigation | `FinanceTrackerAcceptanceTest#onboardingPersistsProfileAndBottomNavigationOpensEveryDestination` |
| Income creation, editing and confirmed deletion | `FinanceTrackerAcceptanceTest#incomeCanBeCreatedEditedAndDeletedOnlyAfterConfirmation` |
| Expense category and validation | `FinanceTrackerAcceptanceTest#expenseRequiresCategoryAndSavesSelectedCategory`; `CategoryAcceptanceTest#renameIconArchiveAndEditHistoricalExpense` |
| Profile and locales | `FinanceTrackerAcceptanceTest#profileSavesNameCurrencyAndBothLanguagesAcrossRecreation`; `ProfileSectionsTest#selectingCategoriesShowsOnlyThatPageAndBackReturnsToMore` |
| Calculator and goals | `FinanceTrackerAcceptanceTest#calculatorAppliesToIncomeAndCancellationPreservesExpenseAmount`, `#goalShowsEmptyStateThenPersistsProgressWithoutInventingForecast` |
| Reports and family | `FinanceTrackerAcceptanceTest#reportScreenShowsPairedPeriodColumnsAndCategoryShares`, `#familyReportShowsPerMemberComparisonAndCategoryShares`, `#familyThreeMonthCsvUsesRealSystemDocumentPicker` |
| Backup and failure handling | `FinanceTrackerAcceptanceTest#fullBackupUiRejectsCorruptionAndRestoresOnlyAfterConfirmation`, `#cancelBackupFilePickerClearsPasswordBeforeRetry` |
| App lock and biometric prompt | `AppLockAcceptanceTest#wrongCodeCannotOpenNavigationAndCorrectCodePreservesRecords`; `BiometricPromptAcceptanceTest#realNonmatchFallsBackAndExplicitRetrySucceeds` |
| Themes across screens | `ReleaseThemeJourneyTest#populatedRussianReportsFamilyAndIncomeSaveAcrossAllThemes` |

Historical 1.1 to 1.15 and 1.15 to 1.17 upgrades and cross-signer migration are excluded from the 1.24 release scope by the owner; these scenarios were not run as part of this release verification. The 1.23 to 1.24 upgrade remains separately documented in the test report.

### Further evidence and remaining gaps

- Home expense widget: `MonthlyExpensesWidgetTest` covers theme availability, hiding, reset and long labels. `HomeProcessRestartTest` checks layout after a process restart.
- Accessibility: `OperationsTabAccessibilityTest#tabsAreAccessibleAtLargeFont` covers the operations tabs in both languages and seven themes; `GoalProgressScreenTest#actualRussianGoalScreenFitsNarrowLargeFontInEveryTheme` covers the goal screen. These do not constitute a full accessibility audit.
- CSV: `ReportExportRecreationTest#pickerResultAfterSavedStateRestoreKeepsCommentsAndEightColumns` checks export after recreation; `PersonalBackupManagerTest#writeFailureRollsBackTransactionsAndNewCategories` checks rollback.
- Themes: `ThemeRealScreensTest#allDesignsKeepRealFormsReportsFamilyAndLockUsableAtLargeText` checks populated real screens with large text. `ThemeRecreationTest#profileChoiceSurvivesActivityRecreationAndAppliesToLock` checks recreation.
- Search: `OperationSearchTest` covers query logic at JVM level; `FinanceTrackerAcceptanceTest#searchFiltersIncomeAndExpenseCommentsAndAmountsOnOperationsScreen` covers the screen flow on an emulator.
- Family data removal: `FinanceTrackerAcceptanceTest#familyReportShowsPerMemberComparisonAndCategoryShares` now checks cancel, confirmed removal and retention of a personal transaction in one screen flow; the Room test separately checks retention of another imported owner.
- Android execution counts and separately executed scenarios are recorded in `testing-1.24.md`; the existence of a test alone does not prove its execution result.
Family removal UI checks cancellation, confirmation and personal-record retention; the Room integration test `FamilyImportManagerTest#deletingImportedOwnerRowsLeavesOtherOwnersAndPersonalTransactionsUntouched` also checks that another owner remains.

An initial search-screen run on 2026-11-15 did not execute because ADB timed out. Later successful runs, including date and category, are recorded below.

Search UI test follow-up: the emulator responded again after restart, but Gradle produced an empty XML suite (zero tests), so its successful status is not a pass. Direct instrumentation then failed before the test because Android user 0 was locked and credential-encrypted preferences were unavailable. A subsequent clean emulator startup attempt did not resolve that condition. That particular attempt did not verify the test; later successful runs are recorded below.

On 2026-11-15 the search screen test above ran on a clean, unlocked FinanceSearch124 API 37 emulator and reported `OK (1 test)` via Android instrumentation. It covers comment and amount searches, both operation types, and no matches; date and category filter UI remain unverified by that test.

On 2026-11-15 the same search UI test was extended and rerun on FinanceSearch124, reporting `OK (1 test)`: comment, amount and date searches, income and expenses, category combined with a search query, and no results. The first extended run timed out because it waited for an offscreen lazy-list row; after checking the visible row before selecting the category, the rerun passed. This is one emulator configuration, not a full accessibility or device matrix.

## Additional scope and negative-case mapping

JVM checks below run in `build-and-test`; Android tests belong to the local full suite unless explicitly named in the PR smoke workflow. Results and skips are recorded in `testing-1.24.md`.

| Function | Positive and negative automated evidence | Remaining limitation |
| --- | --- | --- |
| Overall personal balance | `HomeAllTimeTest#computesAllPersonalRecordsAndReflectsEditsAndDeletion`, `#futureDatedEntriesAreIncludedOnlyInOverallBalance`, `#historicalForeignCurrencyRequiresRateWithoutBlockingCurrentMonth`; `FinanceTrackerAcceptanceTest#homeShowsMonthlyAndOverallBalanceForPersonalHistory` | Individual-record comparison in signed upgrade was not performed. |
| Income and expense comments | `IncomeCommentCsvTest#currentCsvPreservesIncomeComment`, `#unicodeLimitAndInvalidImportAreStrict`; `ExpenseCommentCsvTest#expenseCommentRoundTripsWithCsvEscapes`; `IncomeCommentAcceptanceTest#enterEditAndReopenIncomeComment` | Full real-screen expense editing with all Unicode edge cases is not established here. |
| CSV input limits | `CsvLimitsTest#rejectsOversizedInputWithoutImportingRecords`, `#limitsRowsBeforeBuildingAnUnboundedList`, `#cancellationStopsReadingAndClosesStream`, `#legacyAndCurrentRecordsStillDecodeWithExactText` | Files exceeding configured limits require splitting; no streaming support is claimed. |
| Personal backup merge | `PersonalBackupManagerTest#restoreMergesAndSkipsExistingAndRepeatedIds`, `#malformedFileRejectsEveryRow`, `#corruptUtf8RejectsWholeBackup`; Room `PersonalBackupManagerTest#writeFailureRollsBackTransactionsAndNewCategories` | Cross-signer transition was excluded by owner. |
| Full backup | `EncryptedBackupTest#encryptedRoundTripAndWrongPassword`, `#damagedHeaderCiphertextAndTagAreRejected`; `FullBackupValidationTest#invalidOrDuplicateTransactionsAreRejected`; `FullBackupCaptureTest#capturesProfileTransactionsFamilyCategoriesRatesAndGoal`; `FinanceTrackerAcceptanceTest#fullBackupUiRejectsCorruptionAndRestoresOnlyAfterConfirmation` | Android device-to-device transfer behavior varies by manufacturer and was not tested. |
| Family calculation and clearing | `FamilyReportCalculatorTest#detailRowsReconcileToCombinedCategoriesAndKeepOwners`; Room `FamilyImportManagerTest#deletingImportedOwnerRowsLeavesOtherOwnersAndPersonalTransactionsUntouched`; `FinanceTrackerAcceptanceTest#familyReportShowsPerMemberComparisonAndCategoryShares` | The UI flow now checks personal-record retention; another imported owner is covered by the separate Room test. |
| Goal progress | `GoalProgressTest#nearCompletionNeverClaimsAnUnreachedGoal`, `#completedAndOverTargetClampFillAndRemaining`, `#maximumValuesDoNotOverflowOrRoundUp`; `GoalProgressScreenTest#actualRussianGoalScreenFitsNarrowLargeFontInEveryTheme` | Screen-reader behavior on a physical device was not audited. |
| Update and download verification | `ReleaseSelectionTest#choosesOnlyNewerMatchingAssetWithValidDigestAndTrustedUrl`; `UpdateDownloaderTest#rejectsUntrustedRedirectAndDeletesPartialFile`, `#rejectsWrongDigestAndDeletesPartialFile`, `#networkFailureRemovesTemporaryDownload`; `UpdateValidationTest#updateMustBeNewerAndMatchIdentitySignatureAndDigest` | Signed 1.23 → 1.24 was installed over the old app on phone and emulator; individual rows and biometric preference were not compared end-to-end. |
