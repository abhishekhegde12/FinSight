# FinSight architecture and Java full-stack interview guide

FinSight tracks income and expenses per user. The Angular UI and Spring backend currently run as separate pieces. See the [build journal](01-build-journal.md) for implementation history and exercises.

## Trace the application today

**Browser** — Angular 20 and TypeScript live in `frontend/finsight-frontend/src/app`. The router matches the URL against `app.routes.ts` and displays the selected component. Standalone components declare their own template dependencies.

Open `/add-transaction`. FormsModule supplies NgForm and ngModel. Named controls register with the form, which aggregates values and validity. The template binds ngSubmit to onSubmit(txForm). An invalid form returns early. A valid form logs form.value and calls Router.navigate. The list component manages modal visibility. Refreshing cannot recover a new record because this path never sends it to the backend.

**Backend** — Java 21 and Spring Boot 3.5.9 live in `backend/finsight-backend`. There is no transaction controller yet. The following read path starts with a Java method call.

```text
TransactionService.getTransactionsByUserId(7L)
  -> TransactionRepository.findByUser_UserId(7L)
  -> Hibernate generates a query filtering transactions by user_id
  -> JDBC executes it in PostgreSQL
  -> Hibernate maps rows to Transaction objects
  -> service returns List<Transaction>
```

The query alone cannot distinguish an unknown user from an existing user with no transactions. Both can yield an empty list. The separate getUserById helper explicitly checks existence.

## How the backend comes together

| Layer | What happens in FinSight | Why it matters |
| --- | --- | --- |
| Build and startup | Maven resolves dependencies from pom.xml. The Spring Boot application starts the application context. Component scanning finds @Service classes under com.finsight. Auto-configuration uses dependencies and settings to configure infrastructure such as the datasource. | A missing repository bean can prevent service construction before any request arrives. |
| Dependency injection | Spring supplies the two repository beans to the single TransactionService constructor. The service stores them in final fields. | A unit test can instantiate the service with mock repositories without starting Spring. |
| Service | The service coordinates use cases. getUserById unwraps Optional with orElseThrow, creating an exception only when the lookup is empty. | Centralizing this decision makes create and other operations consistent. |
| Spring Data JPA | Spring creates a proxy implementing TransactionRepository. JpaRepository provides standard operations. The underscore in findByUser_UserId explicitly traverses Transaction.user to User.userId. | Derived method names refer to Java properties. Column names come from mappings. |
| JPA and Hibernate | Jakarta Persistence defines the mapping API. Hibernate implements it, manages entities in a persistence context and translates operations to SQL. JDBC carries database commands through the PostgreSQL driver. | A managed entity can be updated through dirty checking at flush. A detached object no longer receives automatic change tracking. |
| Schema | Flyway applies versioned SQL and records migration history. Hibernate uses ddl-auto validate to compare mappings with the schema. | Put subsequent schema changes in a new migration. Validation does not create missing tables. |

## Read the data model

One user can own many transactions. Transaction.user owns the foreign key through @JoinColumn. PostgreSQL requires user_id to reference an existing user. ON DELETE CASCADE removes that user's transactions on user deletion. This is database behavior independent of JPA cascade settings.

- **Money** — BigDecimal maps to NUMERIC(10,2), allowing eight integer digits and two fractional digits. Construct decimal test values from strings to preserve the intended decimal value.
- **Type** — EnumType.STRING stores the enum name. The SQL CHECK permits INCOME and EXPENSE. Renaming a constant requires coordinating existing data and the constraint.
- **Dates** — LocalDate represents the transaction day. The database supplies timestamp defaults on insert. The current updated_at default alone does not refresh on subsequent updates.
- **Identity** — PostgreSQL generates txn_id. The create operation should accept a new entity internally. An API request DTO should omit generated IDs and ownership fields.

## Current create method

`getUserById` runs first. If it throws, execution stops before the setter. On success, `transaction.setUser(user)` sets the owning side of the relationship in memory. The method now returns `tranRepo.save(transaction)`. For this generated primitive long ID, zero indicates a new entity. Spring Data JPA uses persist for new entities and merge otherwise. Merge can return a different managed instance, which explains why the method returns the repository result. The service now uses jakarta.transaction.Transactional on createTransaction. Spring can apply this boundary through its proxy.

## Create request DTO

The draft carries amount, transaction type, category, description and transaction date. The TransactionType enum limits Java values to INCOME and EXPENSE. A missing value can still be null, so the request needs a separate required-field constraint. The planned JSON property is `type`. Identity, ownership and timestamps stay outside the create request.

### Choosing validation constraints

Use `@NotNull` for a required enum or date. `@NotEmpty` checks length or size on text, collections, maps and arrays. `@NotBlank` also rejects whitespace-only text. Java can compile a mismatched constraint that raises UnexpectedTypeException during validation. Pair `@Positive` and `@Digits(integer = 8, fraction = 2)` with `@NotNull` for the amount. `@Size` allows null, so it can cap optional descriptions at 255 characters.

The amount constraints have separate jobs. `@Positive` and `@Digits` accept null, so `@NotNull` enforces presence. A mismatched enum constraint can fail even for a valid value such as EXPENSE because the provider cannot select a validator for the declared type.

CreateTransactionRequest now uses `@NotNull` alone for type. Hibernate Validator rejected null and accepted EXPENSE. Once the controller exists, test unknown enum names separately because JSON conversion happens before Bean Validation.

## Proposed end-to-end write path

1. Angular validates the form. A future Angular service uses HttpClient to POST JSON. Subscribe to the Observable and navigate after success. Keep the form available on failure.
2. Spring Security filters process the request before MVC dispatch. The security dependency is present. The Angular Auth service is empty and application login integration remains open. Resolve the owner from authenticated identity and verify access on reads and writes.
3. Spring MVC's DispatcherServlet selects a controller method. A message converter uses Jackson to deserialize JSON into a request DTO. Apply @Valid and constraints to reject malformed values before calling the service.
4. A call through a Spring @Transactional service proxy starts or joins a database transaction. Resolve the owner, attach it to the new entity and call save. Spring Data normally uses persist for a new entity and merge for an existing one. Return the save result because merge can return a different managed instance.
5. Hibernate may insert early to obtain an identity key. Flush synchronizes pending changes with the database. Commit makes the transaction durable. An unchecked exception escaping the service normally triggers rollback.
6. Map to a response DTO while required data is available. Return HTTP 201 with the generated ID. Map validation failures to 400 and missing resources to 404 through explicit exception handling. The current IllegalArgumentException does not automatically produce a 404.

### Integration decisions before connecting the form

| Angular control | Backend requirement | Decision |
| --- | --- | --- |
| date, amount | transactionDate, amount | Map the date to ISO format and validate decimal precision. |
| type | INCOME or EXPENSE | Confirm the meaning of Credit and Debit or use the backend names directly. |
| No category control | category is mandatory | Add a category input before sending the request. |
| remarks | description is optional | Agree on the mapping and enforce the 255-character limit. |
| party, vendor, txnNo | No matching fields | Decide what to retain. Keep the generated primary key separate from external references. |

## Lookup helpers and Optional

Both private helpers check for null first. Short-circuit evaluation skips numeric unboxing when the ID is null. For positive IDs, findById returns an Optional. If a row exists, orElseThrow returns the entity. If empty, it calls the supplied lambda to create the exception. A transaction ID alone does not establish ownership. For a user-facing read, scope the lookup to the authenticated user.

## Updating a transaction

Finding a user and a transaction separately proves that both exist. The service now uses User.getUserId() and Long.equals to compare the supplied user's ID with the stored owner's ID before editing. The API must derive the requesting ID from the authenticated identity. Long.equals compares numeric values while == between two Long references checks object identity.

When a caller enters the public transactional update method through the Spring proxy, the lookup and edits share a persistence context. Hibernate detects changes to managed fields at flush. The method now returns that entity directly. For partial updates, check a nullable description before calling isBlank(). Use BigDecimal.signum() to distinguish negative, zero and positive amounts regardless of scale. Comparing object references with != cannot reliably detect zero.

The update method uses `amount.compareTo(BigDecimal.ZERO) > 0`, so zero or negative input leaves the stored amount unchanged. For nullable text, `description != null && !description.isBlank()` works because Java skips the right operand when the left is false.

FinSight now applies this guard in updateTransaction. Omitting the description or submitting whitespace preserves the stored text. Clearing it would require a separate convention.

## Deleting a transaction

The lookup validates the ID and loads a managed transaction. Ownership mismatch throws IllegalArgumentException. TransactionRepository inherits delete(T) and deleteById(ID) from CrudRepository. With JpaRepository<Transaction, Long>, use `delete(transaction)` for the loaded entity or `deleteById(transactionId)` for its Long ID. A future controller must obtain the requesting ID from the authenticated identity.

## Shared ownership check

Update and delete call the private void helper `validateTransactionOwnership` before mutation. It compares the stored owner ID with the supplied ID and throws IllegalArgumentException on mismatch. Both callers obtain the transaction from a lookup that throws if missing. The caller must supply a trusted ID. The service's unrestricted list method needs separate access control before exposure.

## Interview practice

**What does Java pass into createTransaction?** Java passes a copy of each argument's value. For a Transaction, that value is a reference. Calling setUser on the supplied object changes the object the caller can see. Creating a separate Transaction with new copies none of the original fields. Neither operation alone inserts a database row.

**Why use a DTO when an entity already exists?** A DTO controls what clients can submit and receive. It keeps ownership server-controlled and avoids exposing user credential fields or triggering lazy loading during JSON serialization.

**What causes N+1 queries here?** Reading a list and then accessing each lazy user's details can issue extra queries for distinct unloaded users. Inspect SQL first. If owner details are required, consider a fetch join or DTO projection. Reading only transaction fields may need neither.

**Why put @Transactional on the public create method?** It groups lookup and write into one unit of work. In the usual Spring proxy model a private helper called on the same instance does not pass through the proxy. It can participate in the outer transaction.

**How would you debug a disappearing transaction?** Start with the browser Network tab. Today there is no POST. Once connected, inspect the response status, controller binding, service owner lookup, SQL and commit, then confirm the list reloads from the API.

**How would you prove the feature works?** Mock repositories to test service decisions, use a PostgreSQL integration test for mappings and constraints, test HTTP behavior through MockMvc, then submit and reload in the browser. Each check catches a different failure.
