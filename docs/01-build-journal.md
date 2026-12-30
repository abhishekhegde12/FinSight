# FinSight build journal

This journal tracks what we built and how to check it. The [architecture guide](02-architecture.md) explains why it works. Earlier entries come from Git history and the working tree. The first snapshot already contains UI work, so the original setup commands and manual test results are unknown.

## Completed milestones

| When | Work recorded | Where to look |
| --- | --- | --- |
| Dec 2025 | Established the Angular UI and revised the dashboard. The app includes welcome, registration and login screens. | `fed5127a`, `25c9e6b9`, `src/app/app.routes.ts` |
| Jan 12–16, 2026 | Iterated on the transaction table and edit modal. Open and close actions toggle a component boolean. | `32e731a4` through `30e97871`, `view-transaction/` |
| Jan 17–20 | Added the transaction form, template-driven validation and navigation back to the list. | `9c7d0fa4` through `36029039`, `add-transaction/` |
| Jan 21 | Separated frontend and backend, added the Spring Boot entry point and configuration, and established the Flyway V1 migration with users and transactions. | `4313deee`, `f88d9a08`, `9e720dd1` |
| Feb 2–10 | Mapped User, added UserRepository and wrote a startup runner to inspect users. Its configuration and bean annotations are currently commented out. | `4c7335fa`, `2e505295` |
| Oct 14 | Added startup scripts, adjusted ignore rules and cleaned up line endings. | `2da03908`, `scripts/` |
| Oct 28 | Mapped Transaction and TransactionType, including the required relationship to User. | `9b565525` |
| Dec 11 | Added TransactionRepository and TransactionService with all-transaction and per-user reads. | `dd7a1a63` |
| Local changes reviewed Dec 15 | Injected UserRepository and added getUserById. A missing user throws IllegalArgumentException. | Uncommitted changes in TransactionService.java |

## How to reproduce the local checks

1. From the repository root, inspect `git status --short` and `git diff -- '*TransactionService.java'`. Use `git show dd7a1a63` to compare the first service with today's version.
2. In `frontend/finsight-frontend`, install dependencies with `npm ci` using the lockfile, then run `npm start`. Open the add form and submit valid data. Check the browser console and Network tab. Expect navigation and a log entry, with no transaction POST.
3. In `backend/finsight-backend`, use JDK 21 and check the datasource settings in `src/main/resources/application.yaml`. Point them at a disposable local PostgreSQL database before startup because Flyway can modify the schema.
4. Run `.\mvnw.cmd test` and `.\mvnw.cmd spring-boot:run` in PowerShell. Check startup logs for migration and schema validation results. Inspect `flyway_schema_history`, `users` and `transactions` in that database. A context test alone cannot prove the create operation works.

These are suggested checks. This documentation session reviewed source only.

## Current exercise · Create a transaction

**Status** — in progress. Source review confirmed that `createTransaction` now resolves the user and calls `transaction.setUser(user)` on the supplied object. This preserves the input fields and replaces the first draft's empty object. The method now returns `tranRepo.save(transaction)`. The wrapper failed to start, so we used cached Maven 3.9.12 offline with the user repository. Compile passed with classes up to date. `javap -c` confirmed lookup, assignment, save and return. No database or unit tests run yet. Subsequent source review confirmed Jakarta @Transactional on createTransaction. The user ID guard now rejects null and nonpositive IDs. Test null, zero and negative IDs for early rejection before either repository is called.

1. Write a public method returning Transaction and accepting a Long userId and a new Transaction. Reuse getUserById to resolve the owner.
2. Assign that User through setUser. Return the object returned by tranRepo.save. Keep lookup and write in one service transaction using Spring's @Transactional.
3. Write two tests. For an existing user, capture the entity passed to save and verify its owner and the returned result. For a missing user, verify the exception and that save was never called.
4. Verify persistence against PostgreSQL with an existing test user, amount 125.50, type EXPENSE, category Travel and date 2026-12-15. Reload the row and check its generated ID, owner and amount.

## Dec 16, 2026 — Transaction lookup

Source review confirmed that both private lookup helpers reject null and nonpositive IDs before calling findById. The new getTransactionById helper has no caller yet. Check present and missing IDs when wiring it into a service operation. Global exception handling is deferred until after CRUD.

## Dec 27, 2026 — First update draft

Source review confirmed that updateTransaction now calls getTransactionById. The private draft loads a user and saves the unchanged transaction. Next, make the method public and transactional, check ownership before editing, and apply the editable fields. No runtime tests yet.

### Follow-up review

Added User.getUserId() and made updateTransaction public and transactional. The service compares owner IDs with equals before copying amount, description and date. Category and type stay unchanged. Decide which fields are editable and validate required inputs before assigning them. Test a different owner and confirm the stored row stays unchanged.

The next draft returns the managed entity directly and skips null amounts and dates. Source review found two remaining issues. Test a missing description for null safety and a separately constructed BigDecimal("0.00") for numeric zero handling.

Follow-up source review confirmed that compareTo accepts only positive amounts and the description guard now checks for null before calling isBlank(). Null and blank descriptions preserve the existing value. Runtime tests remain pending.

### Delete review

The corrected method passes the loaded transaction to delete. Update and delete now call a shared throwing guard before any change. Maven compile reported up-to-date classes. javap confirmed both calls. A temporary Java test using a repository stub verified that an owner could edit the description and request deletion, while a different user triggered exceptions without changing the entity or calling delete. Database persistence remains untested.

## Dec 29, 2026 — Create request DTO

Added five input fields and imported TransactionType and LocalDate. Maven recompiled all nine backend sources successfully. The class and filename still begin with lowercase c. Align the transactionType field with the planned API name type before adding validation.

## Dec 30, 2026 — Validation review

The DTO now uses CreateTransactionRequest and type. A Java 21 compilation and a temporary Hibernate Validator test showed that null amount and category fail validation and null description is allowed. The enum and date raised HV000030 because @NotEmpty has no validator for those types. Replace both with @NotNull and add numeric and length limits. Git still records the lowercase filename.

Follow-up compilation succeeded. Of 17 temporary field checks, 15 passed across amount, date, category and description. Both null and EXPENSE triggered HV000030 on type. Replace the remaining @NotEmpty with @NotNull and remove the unused import.

Removed the incompatible @NotEmpty annotation and import. The Java 21 DTO compiled and all 17 temporary Hibernate Validator field checks passed, including missing type and EXPENSE. HTTP request validation remains untested.

## Next milestones

- Add permanent regression tests and scope reads to the requesting user.
- Agree on the form fields and API contract. Add request and response DTOs, validation, controller, exception handling and authenticated user resolution.
- Test the API, connect Angular and confirm a saved transaction survives a page reload.

For each exercise, record the change, reason, files, checks actually run, outcome and any unresolved decision. Update the linked guide when the runtime flow changes.
