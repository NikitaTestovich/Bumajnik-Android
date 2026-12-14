# Bumajnik 1.27 · Screen behavior

Released December 14, 2026, version code 12. Baseline 1.26 (11). The package, signing identity for compatible releases, Room schema, original transaction values, CSV columns and backup formats stay unchanged.

## Home

- Preserve visibility and order of all stored blocks. Keep both quick actions equally sized. The theme determines accent, income and expense colors.
- In the monthly balance card, display the share of income spent when both totals are known and income is positive. Above 100%, state the excess amount. Omit the percentage for zero income or missing rates. Keep the lifetime balance below monthly expenses.
- The latest entry identifies income with a circled plus and expense with a circled minus. Include a text label and a signed amount so color is optional information. Expenses retain their category icon. Show the comment if present, date and original currency.
- Localize displayed money to the interface language. Group thousands, keep two decimal digits and bind the currency code to the amount with a nonbreaking space. Keep DD-MM-YYYY for dates and existing CSV serialization.

## Operations

Group by transaction date, newest first. Show totals of matching entries per original currency. A single-currency day places the currency in its heading. Mixed days repeat codes in individual rows. The current month total remains independent of search. Accept grouped and ungrouped amounts, comments, dates and the expense category filter. Tapping the entry edits it. Its menu also offers edit and delete. Ask for confirmation before deletion.

Keep the add action outside the scrolling entries. Show field errors at the source. Allow only one active save and allow a retry after failure. Successful writes return through the main thread. If a monthly total exceeds the supported range, show a localized error and keep the original records editable. Never substitute a rounded or wrapped total.

## Personal and family reports

- The personal report starts with a compact period selector. Tapping its row reveals the date fields. Validate each field before applying a period. A bad range must not silently change the displayed result. Export choices are the exchange CSV and spreadsheet XLSX in one menu.
- Compare the applied period with the existing previous period using the same conversion rules. Hide redundant zero bars, preserve the absolute comparison on demand and distinguish a missing comparison from zero.
- For either report, preserve the category context in the ring and selected row. Preview the first three entries or fewer. For longer lists use a separate full-screen, lazily rendered list. The category name stays in the heading after scrolling past the summary. Back closes the list without resetting the report scroll position. Show date, amount and optional comment. Family adds the member and the original amount if converted. Count each purchase once.

## Settings and Profile

Keep Profile first and expense categories second. Group protection and data, financial tools and the application section. Display the installed version locally. A manual update check remains a separate action. A single language can be selected. Name, language and main currency form a draft. Saving requires a nonblank name. The system and toolbar Back actions offer to discard unsaved changes or resume editing. A theme change applies immediately and survives discarding the draft.

## Verification

[Coverage inventory](../test-coverage-matrix.md) · [Test record](../testing-1.27.md) · [Contributor checks](../CONTRIBUTING.md)

Android CI runs on pull requests and pushes to main. The release checklist requires verifying both the final pull request and the resulting main commit. Signing and publishing stay manual.
