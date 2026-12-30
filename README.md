# Library Management System

A PostgreSQL-backed Java command-line library system. The application uses JDBC and a service/DAO architecture: services validate user input and enforce application rules, DAOs execute SQL (with transactions for multi-step changes), and model classes carry records between layers. Passwords are stored as Argon2id hashes using the Bouncy Castle dependency.

## Features

- Public book and category browsing; staff catalog and physical-copy management.
- Member and staff account/profile administration, with administrator-only provisioning and role changes.
- Borrowing history for member and staff profiles, including returned, borrowed, and overdue loans.
- Checkout, return, overdue status, fines, fine adjustments, and payment recording.
- Database-enforced foreign keys, checks, triggers, and indexes for core relationships and circulation invariants.
- One-time first-administrator bootstrap; no demo users or passwords are inserted by the SQL seed.

## Requirements

- JDK 25 or later (the Maven build targets Java 25).
- PostgreSQL 14 or later, either installed locally or running in Docker.
- `psql` and `curl` for applying the optional catalog seed. Both are run on the machine executing the seed script.
- Maven resolves PostgreSQL JDBC, Bouncy Castle, and JavaFX from Maven Central.
- Run all commands from the repository root; the app reads `database/local.properties` relative to the current working directory.

The Maven build compiles the source in `src/` and resolves its dependencies from Maven Central; it does not use the checked-in JARs in `lib/`.

## Database setup

Apply the schema before launching the Java application. The schema is wrapped in a transaction and creates/upgrades the application tables, constraints, triggers, and indexes. It does not create a database or seed demo records. It can be applied to a fresh database or a database created by an earlier version of this project schema. Review and back up an existing database before applying schema changes.

### PostgreSQL installed on this machine

Create the database (use a PostgreSQL role that has permission to create databases):

```sh
createdb lmsdb
```

Apply the schema and optionally load the demo catalog:

```sh
psql -d lmsdb -v ON_ERROR_STOP=1 -f database/schema.sql
psql -d lmsdb -v ON_ERROR_STOP=1 -f data.sql
```

If the database already exists, skip `createdb`. If you connect through TCP or use a non-default role, provide the appropriate `-h`, `-p`, and `-U` arguments to `psql`; for example, `psql -h localhost -p 5432 -U lmsuser -d lmsdb ...`. PostgreSQL may prompt for the password. The `data.sql` script is optional, uses `curl` through the local `psql` client, and requires internet access.

### PostgreSQL in Docker

Start a disposable local development database with a published host port and a non-production password:

```sh
docker run --name lms-postgres \
	-e POSTGRES_DB=lmsdb \
	-e POSTGRES_USER=lmsuser \
	-e POSTGRES_PASSWORD=replace-this-local-password \
	-p 5432:5432 \
	-d postgres:17
```

Apply the schema from the repository root by streaming it into `psql` inside the container (no host `psql` install is needed for this schema step):

```sh
docker exec -i lms-postgres psql -U lmsuser -d lmsdb -v ON_ERROR_STOP=1 < database/schema.sql
```

To load the optional catalog seed, install/use `psql` and `curl` on the host and connect to the published Docker port. `psql`’s `\copy ... FROM PROGRAM` runs `curl` on the machine running `psql`, not inside PostgreSQL:

```sh
psql -h localhost -p 5432 -U lmsuser -d lmsdb -v ON_ERROR_STOP=1 -f database/data.sql
```

If port 5432 is already occupied, publish another host port (for example `-p 55432:5432`) and use port `55432` in both the `psql` command and JDBC URL below. Keep the container running between application sessions; stop/remove it with `docker stop lms-postgres` and `docker rm lms-postgres`. This example does not configure persistent storage: removing the container removes its database data.

### Verify the database

```sh
psql -h localhost -p 5432 -U lmsuser -d lmsdb -c '\dt'
psql -h localhost -p 5432 -U lmsuser -d lmsdb -c \
	"SELECT (SELECT count(*) FROM categories) AS categories, (SELECT count(*) FROM books) AS books, (SELECT count(*) FROM book_copies) AS copies;"
```

The schema includes `categories`, `users`, `books`, `members`, `staff`, `book_copies`, `loans`, `fines`, and `fine_adjustments`. Loan status is derived from its dates/return state rather than stored separately. Fine payments are stored on `fines`; there is no separate payments table.

## Optional demo catalog seed

`data.sql` seeds **exactly 1,000 real book records** (with checksum-valid ISBN-10 identifiers), 20 genre categories, and 3,020 physical copies (one to five per book). Titles, authors, years, and ISBNs are imported from the pinned `goodbooks-10k` public dataset; the category for each title is selected from its most popular mapped Goodreads shelf among the included genres. The script imports only into `categories`, `books`, and `book_copies`—it does not touch users, members, staff, loans, or fines.

The seed is repeatable: category names and ISBNs are unique keys, and copy barcodes are deterministic, so rerunning it does not duplicate seeded rows. Existing seeded book catalog fields are refreshed; existing copy statuses are preserved. It requires `psql` and `curl` on the client machine, plus network access to the pinned GitHub revision. Source and license: [goodbooks-10k](https://github.com/zygmuntz/goodbooks-10k), CC BY-SA 4.0. The SQL checks that 1,000 valid source rows were loaded and aborts if the selected data is insufficient.

No circulation records are seeded: valid loans require existing user, borrower profile, and staff rows, while the seed intentionally leaves all user creation to the application bootstrap and account workflows. After creating accounts, use the CLI to exercise checkout/return and fine logic so every loan points to a real copy and real account.

## Configure the Java database connection

Copy the example and edit the local-only file:

```sh
cp database/local.properties.example database/local.properties
```

Set these three Java properties (no quotes around the values):

```properties
db.url=jdbc:postgresql://localhost:5432/lmsdb
db.user=lmsuser
db.password=replace-this-local-password
```

For a locally installed PostgreSQL instance, use the role/password configured on that server. For the Docker example above, the values shown match its user/database/password. If you mapped a different host port, update the JDBC URL, for example `jdbc:postgresql://localhost:55432/lmsdb`. `db.url` must be a PostgreSQL JDBC URL. The application requires all three nonblank settings and loads `database/local.properties` relative to the project root. That file is ignored by Git; never commit real credentials. Do not put credentials in the JDBC URL.

## Compile, bootstrap, and run

From the project root:

```sh
mvn clean install
```

The first account must be an administrator. On an empty `users` table, run the one-time setup and follow the prompts:

```sh
mvn exec:java -Dexec.args="--bootstrap-admin"
```

Bootstrap creates the administrator's user and staff profile transactionally and refuses if any user already exists. Then launch the normal CLI:

```sh
mvn exec:java
```

The database must be reachable even to start the CLI. Public users can browse books/categories and sign in; active staff/admin users can manage catalog, accounts (subject to role), circulation, and fines. Staff/admin accounts are needed to record circulation, and members need member profiles to borrow. The default loan periods and fine rate are in `main.java.library.utils.LibrarySettings`; each loan keeps a fine-rate snapshot. Fine payments and adjustments are recorded transactionally.

## Project structure

```text
.
├── README.md
├── data.sql                         # Optional repeatable 1,000-book catalog seed
├── database/
│   ├── local.properties.example     # JDBC config template (copy to local.properties)
│   └── schema.sql                   # PostgreSQL DDL, constraints, triggers, indexes
├── lib/
│   ├── postgresql-42.7.15.jar
│   └── bcprov-jdk18on-1.87.jar
├── src/library/
│   ├── Main.java                    # Application entry point
│   ├── daos/                        # JDBC persistence and transaction boundaries
│   ├── exceptions/                  # Application exception type
│   ├── interfaces/                 # Shared service contract
│   ├── models/
│   │   ├── catalogs/                # Books, categories, physical copies
│   │   ├── loans/                   # Loans, fines, adjustments, enum states
│   │   └── users/                   # Users, members, staff, enum roles
│   ├── services/                    # Validation, business rules, authorization
│   ├── uis/                         # Console menu and table formatting
│   └── utils/                       # JDBC config, transactions, hashing, validation
├── bin/                             # Compiled .class files (generated)
├── .classpath / .project            # Eclipse project metadata
└── .gitignore                       # Excludes local properties and build output
```

Layering: `Main` starts the UI; `MainMenu` calls services; services coordinate validation, authorization, and DAOs; DAOs map SQL rows to mutable model objects. The schema is the source of truth for database constraints. `Validator` is a legacy/general helper and is not currently used by the active service flows.

## Method inventory

The tables below list source-declared methods and constructors. For bean models, getter/setter pairs are listed by property; enum files contain only the constants shown. The method table describes the Java source API, not generated JVM methods.

### Entry point, shared API, utilities, and UI

| File | Methods / constructors and purpose |
|---|---|
| [Main.java](src/main/java/library/Main.java) | `main(String[])` — checks database connectivity, runs first-admin setup when requested, otherwise starts the menu. |
| [CrudService.java](src/main/java/library/interfaces/CrudService.java) | `listAll()`, `findById(int)`, `create(T)`, `update(T)`, `delete(int)` — generic service CRUD contract. |
| [LibraryException.java](src/main/java/library/exceptions/LibraryException.java) | `LibraryException(String)` and `LibraryException(String, Throwable)` — create application exceptions with a message, optionally preserving the cause. |
| [DatabaseConnection.java](src/main/java/library/utils/DatabaseConnection.java) | Private constructor; `getConnection()` — loads local properties and opens JDBC; `requiredProperty(Properties,String)` — rejects missing/blank settings. |
| [DatabaseHelper.java](src/main/java/library/utils/DatabaseHelper.java) | `inTransaction(SqlOperation)` — commits successful work or rolls back; private `rollback(Connection,Throwable)` — performs rollback and preserves rollback failure; nested `SqlOperation.execute(Connection)` — callback for transaction work. |
| [LibrarySettings.java](src/main/java/library/utils/LibrarySettings.java) | Private constructor; constants define member/staff loan periods and the default fine rate. |
| [PasswordHasher.java](src/main/java/library/utils/PasswordHasher.java) | `hash(char[])` — generates Argon2id PHC hash; `verify(char[],String)` — verifies password; private `parameters(...)`, `parse(String)`, `requirePassword(char[])` — build parameters, validate/parse hashes, validate input. |
| [Validator.java](src/main/java/library/utils/Validator.java) | Private constructor; `required(...)`, `text(...)`, `parseInt(...)`, `parseDouble(...)`, `parseDate(...)`, `positiveValue(...)`, `positiveId(...)`, `id(...)` — generic text/number/date validation; `bookYear(int)`, `name(String)`, `gender(String)`, `phone(String)`, `studentAge(int)`, `studentYear(int)`, `staffAge(int)`, `hiredDate(LocalDate)`, `salary(double)` — domain validation; private `range(...)` — common range check. This helper is not called by current service workflows. |
| [TablePrinter.java](src/main/java/library/uis/TablePrinter.java) | `print(String[],List<String[]>)` — sizes and prints a table; private `printRow(String[],int[])` — prints one padded row. |

### Data access objects (DAOs)

| File | Methods / constructors and purpose |
|---|---|
| [BookDao.java](src/main/java/library/daos/BookDao.java) | `findById(int)`, `listAll()`, `findByNameOrAuthor(String)` — retrieve/search books; `create(Book)`, `update(Book)`, `delete(int)` — persist catalog changes; private `mapBook(ResultSet)` maps joined rows; `requireBook(Book)` validates input. |
| [BookCopyDao.java](src/main/java/library/daos/BookCopyDao.java) | `findById(int)`, `listAll()`, `listByBookId(int)` — retrieve copies; `create(BookCopy)`, `update(BookCopy)`, `updateIfNotOnLoan(BookCopy,CopyStatus)`, `delete(int)` — persist copies, conditionally blocking changes while loaned; private `mapBookCopy(ResultSet)`, `requireBookCopy(BookCopy)` — map and validate. |
| [CategoryDao.java](src/main/java/library/daos/CategoryDao.java) | `findById(int)`, `findByName(String)`, `listAll()` — retrieve categories; `create(Category)`, `update(Category)`, `delete(int)` — persist category changes; private `mapCategory(ResultSet)` maps a row; `findBooksByCategoryId(Connection,int)` loads its books. |
| [UserDao.java](src/main/java/library/daos/UserDao.java) | `findById(int)`, `findByEmailForAuthentication(String)`, `findByIdForAuthentication(int)`, `listAll()` — retrieve accounts/authentication data; `create(User)`, `update(User)`, `delete(int)`, `updateByAdmin(...)` — account persistence/admin changes; `updateOwnMemberProfile(...)`, `updateMemberProfileByStaff(...)`, `updateProfileByAdmin(...)` — role-specific profile edits; `deactivateByAdmin(...)`, `changeOwnPassword(...)`, `resetMemberPassword(...)` — account state/password operations. Helpers: `updateProfile(...)`, `lockProfileAccounts(...)`, `canEditProfile(...)`, `requireProfile(...)`, `lockActiveAdminAndTarget(...)`, `roleMatchesExistingProfiles(...)`, `requirePasswordHash(...)`, `mapUser(ResultSet)`, `bindUser(...)`, `requireUser(User)`, `requireId(...)`, `requireText(...)` — transaction authorization, locking, row mapping, binding, validation. Nested `ProfileEditor` enum distinguishes member-self, staff-member, and admin updates. |
| [MemberDao.java](src/main/java/library/daos/MemberDao.java) | `findById(int)`, `findByUserId(int)`, `findByMembershipNumber(String)`, `listAll()` — retrieve member profiles; `create(Member)`, `update(Member)`, `delete(int)` — CRUD; `createByStaff(...)`, `updateByStaff(...)` — staff-authorized member operations. Helpers: `mapMember(ResultSet)`, `hasRequiredUserRole(...)`, `hasActiveStaffOrAdminActor(...)`, `requireMember(Member)`, `setTimestamp(...)`, `requireId(...)`, `requireText(...)` — mapping, authorization, and validation. |
| [StaffDao.java](src/main/java/library/daos/StaffDao.java) | `findById(int)`, `findByUserId(int)`, `listAll()` — retrieve staff profiles; `create(Staff)`, `update(Staff)`, `delete(int)` — profile CRUD; `createStaffByAdmin(...)`, `createAdminByAdmin(...)`, `bootstrapFirstAdmin(...)` — provision accounts/profiles transactionally; `updateByAdmin(...)`, `promoteToAdminByAdmin(...)`, `demoteAdminByAdmin(...)` — administrator operations. Helpers: `mapStaff(ResultSet)`, `hasRequiredUserRole(...)`, `mayUpdateStaffUser(...)`, `requireStaff(Staff)`, `setTimestamp(...)`, `requireId(...)`, `hasActiveAdminActor(...)`, `requireText(...)` — map and enforce role/profile rules. |
| [LoanDao.java](src/main/java/library/daos/LoanDao.java) | `findById(int)`, `listAll()`, `findByBorrowerId(int)` — retrieve loans, including a borrower's history; `checkOut(Loan)`, `returnBook(Loan,int)` — transactionally check out/return; `isReturned(Loan)`, `isOverdue(Loan)`, `getStatus(Loan)` — derive loan state. Helpers: `findStaffUserId(...)`, `lockUsers(...)`, `isActiveCirculationActor(...)`, `lockEligibleBorrowerProfile(...)`, `countActiveLoans(...)`, `lockCirculatingCopy(...)`, `hasActiveLoan(...)`, `mapLoan(ResultSet)`, `toLocalDateTime(Timestamp)`, `requireLoan(Loan)`, `requirePositiveId(...)` — lock and check circulation records, map and validate. |
| [FineDao.java](src/main/java/library/daos/FineDao.java) | `findById(int)`, `findByLoanId(int)`, `listAll()`, `findAdjustmentsByFineId(int)` — retrieve fines/history; `calculateOverdueForLoan(...)`, `calculateAllOverdue(...)` — calculate fines; `adjustUnpaidFine(...)`, `markPaid(...)` — adjust/audit or record payment; `create(Fine)`, `update(Fine)`, `delete(int)` — explicitly reject unsupported generic fine CRUD. Helpers: `mapFine(ResultSet)`, `mapAdjustment(ResultSet)`, `toLocalDateTime(Timestamp)`, package-private static `calculateForLoan(...)` — calculate/update a fine in an existing transaction; `lockActiveActorStaffId(...)`, `toDateTime(Timestamp)`, `requireAmount(...)`, `requireText(...)`, `requireTimestamp(...)`, `requireId(...)` — authorization, conversion, validation. |

### Services

| File | Methods / constructors and purpose |
|---|---|
| [BookService.java](src/main/java/library/services/BookService.java) | Default and dependency-injection constructors; `listAll()`, `findById(int)`, `findByNameOrAuthor(String)` — browse/search; `createBook(...)`, `updateBook(...)`, `deleteBook(...)` — staff/admin catalog operations. Helpers `requireCategoryExists(...)`, `normalize(Book,boolean)`, `requiredText(...)`, `optionalText(...)`, `requireId(...)` validate catalog data. |
| [BookCopyService.java](src/main/java/library/services/BookCopyService.java) | Default and DAO-injection constructors; `listAll()`, `findById(int)` — retrieve copies; `createCopy(...)`, `updateBarcode(...)`, `changeStatus(...)`, `withdrawCopy(...)` — manage physical inventory. Helpers `requireBookExists(...)`, `normalizeBarcode(...)`, `requireId(...)` check references and inputs. |
| [CategoryService.java](src/main/java/library/services/CategoryService.java) | Default and DAO-injection constructors; `listAll()`, `findById(int)`, `findByName(String)` — retrieve categories; `createCategory(...)`, `updateCategory(...)`, `deleteCategory(...)` — staff/admin maintenance. Helpers `normalize(Category,boolean)`, `containsLineBreakOrNul(String)`, `requireId(...)` validate input. |
| [CatalogAuthorization.java](src/main/java/library/services/CatalogAuthorization.java) | Private constructor; package-private `requireStaffOrAdmin(UserDao,int)` — shared catalog mutation authorization. |
| [MemberService.java](src/main/java/library/services/MemberService.java) | Default and injected constructors; `registerMember(...)` — create member account/profile; `findById(int)`, `findByUserId(int)`, `listAll()` — retrieve members; `updateMemberByStaff(...)` — update status/loan limit. Helpers `validateAccount(User)`, `validatePassword(char[])`, `normalizeEmail(String)`, `requiredText(...)`, `requireId(...)`, `generateMembershipNumber()`, `copyWithoutPassword(User)` — validate, generate IDs, remove password data from results. |
| [StaffService.java](src/main/java/library/services/StaffService.java) | Default and injected constructors; `registerStaff(...)`, `provisionAdmin(...)`, `bootstrapFirstAdmin(...)` — provision staff/admin accounts; `findById(int)`, `findByUserId(int)`, `listAll()` — retrieve staff; `updateStaffByAdmin(...)`, `promoteToAdmin(...)`, `demoteAdmin(...)` — administrator changes. Helpers `prepareProvisioning(...)`, `normalizeEmail(String)`, `requiredText(...)`, `requireId(...)`, `copyWithoutPassword(User)` — validate and sanitize. |
| [UserService.java](src/main/java/library/services/UserService.java) | Default and injected constructors; `authenticate(...)`, `findAccountById(int)` — sign in/retrieve account; `updateAccountByAdmin(...)`, `updateOwnMemberProfile(...)`, `updateMemberProfileByStaff(...)`, `updateProfileByAdmin(...)` — apply authorized updates; `deactivateAccountByAdmin(...)`, `changeOwnPassword(...)`, `resetMemberPasswordByAdmin(...)` — account state/password operations. Helpers `validateAndNormalizeAccount(User)`, `normalizeProfile(...)`, `normalizeAccountEmail(String)`, `normalizeLoginEmail(String)`, `requiredField(...)`, `validateNewPassword(char[])`, `requireId(...)`, `invalidCredentials()`, `withoutPasswordHash(User)`, `clear(char[])` — normalize/check input and protect password data. |
| [LoanService.java](src/main/java/library/services/LoanService.java) | Default/injected constructors (optionally with loan periods and `Clock`); `listAll()`, `listByBorrowerId(int)`, `findById(int)` — retrieve loans/history; `getStatus(Loan)` — expose derived status; two `checkOutBook(...)` overloads — checkout at default or supplied fine rate; `returnBook(...)` — return a loan. Helpers `requireActiveCirculationActor(...)`, `requireEligibleBorrower(...)`, `requireCirculatingCopy(...)`, `requireId(...)`, `normalizeFineRate(...)` enforce eligibility and normalize rate. Nested `Borrower` stores borrower loan-duration rules. |
| [FineService.java](src/main/java/library/services/FineService.java) | Default/injected constructors (optionally with `Clock`); `listAll()`, `findById(int)`, `getAdjustmentHistory(...)` — query fines/history; `calculateForLoan(...)`, `calculateAllOverdue(...)` — calculate/scan overdue fines; `adjustAmount(...)`, `markPaid(...)` — adjust or pay. Helpers `requireActiveStaffOrAdmin(...)`, `normalizeAmount(...)`, `normalizeReason(...)`, `requireId(...)` authorize and validate. |

### Console UI

| File | Methods / constructors and purpose |
|---|---|
| [MainMenu.java](src/main/java/library/uis/MainMenu.java) | Constructors: `MainMenu()` wires defaults; package-private `MainMenu(Scanner,...)` supports injected services. Run/bootstrap: `run()`, `bootstrapFirstAdmin()`. Rendering/routing: `printMenu()`, `printHomeMenu()`, `printMenuSection(...)`, `dispatch(int)`, `dispatchHome(int)`, `dispatchCatalog(int)`, `dispatchBooks(int)`, `dispatchCategories(int)`, `dispatchCopies(int)`, `dispatchPeople(int)`, `dispatchMembers(int)`, `dispatchStaff(int)`, `dispatchCirculation(int)`, `dispatchFines(int)`, `dispatchAdministration(int)`, `dispatchAccounts(int)`. Sign-in: `signIn()`, `changePassword()`. Catalog: `listBooks()`, `searchBooksByNameOrAuthor()`, `listCategories()`, `updateBook()`, `deleteBook()`, `updateCategory()`, `deleteCategory()`, `listCopies()`, `updateCopyBarcode()`, `changeCopyStatus()`, `addCategory()`, `addBook()`, `addCopy()`, `copyRow(BookCopy)`. Record display: `printBook(Book)`, `printCategory(Category)`, `printCopy(BookCopy)`, `listMembers()`, `listStaff()`, `fullName(User)`, `printMember(Member)`, `printStaff(Staff)`, `printUser(User)`, `printLoan(Loan)`, `printBorrowingHistory(int)`, `printFineAdjustments()`, `listLoans()`, `listFines()`, `printFines(List<Fine>)`, `printFine(Fine)`. People/accounts: `updateOwnMemberProfile()`, `editMemberProfile()`, `editAnyUserProfile()`, `readEditedProfile(User)`, `validateEmail(String)`, `validatePhone(String)`, `updateMemberStatus()`, `updateStaffProfile()`, `promoteStaff()`, `demoteAdmin()`, `updateAccountRoleAndState()`, `resetMemberPassword()`, `registerMember()`, `registerStaff()`, `provisionAdmin()`, `readAccount()`, `readStaffProfile()`, `readOptionalGender()`, `deactivateAccount()`. Circulation/fines: `checkout(boolean)`, `returnLoan()`, `scanAllFines()`, `calculateFine()`, `adjustFine()`, `payFine()`. Authorization: `requireStaff()`, `requireAdmin()`, `isStaff()`, `isAdmin()`. Input: `prompt(String)`, generic `ask(String,Parser<T>)`, `readName(String)`, `readEmail(String)`, `readOptionalPhone(String)`, `readRequiredText(...)`, `readOptionalText(...)`, `readEditedRequiredText(...)`, `readEditedOptionalText(...)`, `readEditedInt(...)`, `readEditedMoney(...)`, `confirm(String)`, `requiredText(...)`, `optionalText(...)`, `containsUnsafeText(String)`, `readInt(...)`, `readMenuChoice()`, `readMoney(...)`, `parseMoney(...)`, `readPassword(...)`, `isCancel(char[])`. Formatting: `printTable(...)`, `singleRow(String[])`, `display(String,int)`, `valueOrDash(String)`. Nested `MenuSection` enum contains screen names; nested `Parser<T>.parse(String)` parses prompt values; `CancelledException` represents a user cancel. |

### Models and enums

| File | Methods / fields and purpose |
|---|---|
| [Book.java](src/main/java/library/models/catalogs/Book.java) | `getId()`/`setId(int)`, `getTitle()`/`setTitle(String)`, `getIsbn()`/`setIsbn(String)`, `getDescription()`/`setDescription(String)`, `getCategoryId()`/`setCategoryId(int)`, `getPublicationYear()`/`setPublicationYear(int)`, `getAuthor()`/`setAuthor(String)`, `getCategoryName()`/`setCategoryName(String)`, `getCopies()`/`setCopies(List<BookCopy>)` — expose book fields; `getCopyCount()` counts loaded copies; `toString()` formats a short display. |
| [BookCopy.java](src/main/java/library/models/catalogs/BookCopy.java) | `getId()`/`setId(int)`, `getBookId()`/`setBookId(int)`, `getTitle()`/`setTitle(String)`, `getBarcode()`/`setBarcode(String)`, `getStatus()`/`setStatus(CopyStatus)`, `hasActiveLoan()`/`setHasActiveLoan(boolean)` — expose copy data; `getDisplayStatus()` derives available/borrowed display state. |
| [Category.java](src/main/java/library/models/catalogs/Category.java) | `getId()`/`setId(int)`, `getName()`/`setName(String)`, `getDescription()`/`setDescription(String)`, `getBooks()`/`setBooks(List<Book>)` — expose category data and loaded books. |
| [CopyStatus.java](src/main/java/library/models/catalogs/CopyStatus.java) | Enum values: `INCIRCULATION`, `LOST`, `DAMAGED`, `WITHDRAWN`. |
| [Loan.java](src/main/java/library/models/loans/Loan.java) | Accessor pairs `getId()`/`setId(int)`, `getBookCopyId()`/`setBookCopyId(int)`, `getBookCopyDisplayName()`/`setBookCopyDisplayName(String)`, `getBorrowerId()`/`setBorrowerId(int)`, `getBorrowerName()`/`setBorrowerName(String)`, `getLoanedByStaffId()`/`setLoanedByStaffId(int)`, `getLoanedByStaffName()`/`setLoanedByStaffName(String)`, `getReceivedByStaffId()`/`setReceivedByStaffId(Integer)`, `getReceivedByStaffName()`/`setReceivedByStaffName(String)`, `getLoanedAt()`/`setLoanedAt(LocalDateTime)`, `getDueAt()`/`setDueAt(LocalDateTime)`, `getReturnedAt()`/`setReturnedAt(LocalDateTime)`, `getFineRatePerDay()`/`setFineRatePerDay(BigDecimal)` — expose loan data and its fine-rate snapshot. |
| [LoanStatus.java](src/main/java/library/models/loans/LoanStatus.java) | Enum values `BORROWED`, `OVERDUE`, `RETURNED`; derived by the DAO, not stored in the database. |
| [Fine.java](src/main/java/library/models/loans/Fine.java) | Accessor pairs `getId()`/`setId(int)`, `getLoanId()`/`setLoanId(int)`, `getLoanDisplayName()`/`setLoanDisplayName(String)`, `getDaysOverdue()`/`setDaysOverdue(int)`, `getAmount()`/`setAmount(BigDecimal)`, `getIssuedAt()`/`setIssuedAt(LocalDateTime)`, `getPaidAt()`/`setPaidAt(LocalDateTime)`, `getStatus()`/`setStatus(FineStatus)`, `getPaidByStaffId()`/`setPaidByStaffId(Integer)`, `getPaidByStaffName()`/`setPaidByStaffName(String)`, `getFineRate()`/`setFineRate(BigDecimal)`, `getPaymentMethod()`/`setPaymentMethod(PaymentMethod)` — expose fine and payment details. |
| [FineAdjustment.java](src/main/java/library/models/loans/FineAdjustment.java) | Accessor pairs `getId()`/`setId(int)`, `getFineId()`/`setFineId(int)`, `getFineDisplayName()`/`setFineDisplayName(String)`, `getPreviousAmount()`/`setPreviousAmount(BigDecimal)`, `getNewAmount()`/`setNewAmount(BigDecimal)`, `getAdjustedByStaffId()`/`setAdjustedByStaffId(int)`, `getAdjustedByStaffName()`/`setAdjustedByStaffName(String)`, `getAdjustedAt()`/`setAdjustedAt(LocalDateTime)`, `getReason()`/`setReason(String)` — expose the adjustment and its audit information. |
| [FineStatus.java](src/main/java/library/models/loans/FineStatus.java) | Enum values: `UNPAID`, `PAID`. |
| [PaymentMethod.java](src/main/java/library/models/loans/PaymentMethod.java) | Enum values: `CASH`, `KHQR_ABA`. |
| [User.java](src/main/java/library/models/users/User.java) | Accessor pairs `getId()`/`setId(int)`, `getFirstName()`/`setFirstName(String)`, `getLastName()`/`setLastName(String)`, `getRole()`/`setRole(Role)`, `getEmail()`/`setEmail(String)`, `getGender()`/`setGender(Gender)`, `getPhone()`/`setPhone(String)`, `getPasswordHash()`/`setPasswordHash(String)`, `isActive()`/`setActive(boolean)` — expose account fields. Services normally remove the password hash from returned users. |
| [Member.java](src/main/java/library/models/users/Member.java) | Accessor pairs `getId()`/`setId(int)`, `getUserId()`/`setUserId(int)`, `getUser()`/`setUser(User)`, `getMembershipNumber()`/`setMembershipNumber(String)`, `getJoinedAt()`/`setJoinedAt(LocalDateTime)`, `getStatus()`/`setStatus(MemberStatus)`, `getMaxActiveLoans()`/`setMaxActiveLoans(int)`, `getLoans()`/`setLoans(List<Loan>)` — expose profile data and optionally loaded loans. |
| [Staff.java](src/main/java/library/models/users/Staff.java) | Accessor pairs `getId()`/`setId(int)`, `getUserId()`/`setUserId(int)`, `getUser()`/`setUser(User)`, `getHiredAt()`/`setHiredAt(LocalDateTime)`, `getPosition()`/`setPosition(String)`, `getMaxActiveLoans()`/`setMaxActiveLoans(int)`, `getSalary()`/`setSalary(BigDecimal)` — expose staff profile data. |
| [Gender.java](src/main/java/library/models/users/Gender.java) | Enum values: `MALE`, `FEMALE`, `OTHER`. |
| [MemberStatus.java](src/main/java/library/models/users/MemberStatus.java) | Enum values: `ACTIVE`, `SUSPENDED`. |
| [Role.java](src/main/java/library/models/users/Role.java) | Enum values: `MEMBER`, `STAFF`, `ADMIN`. |

## Notes and known behavior

- `DatabaseHelper.inTransaction()` rolls back on false results or exceptions. Checkout/return and fine/account provisioning operations also recheck key authorization and availability conditions within their database transactions.
- `loans.returned_at IS NULL` identifies active loans; a partial unique index prevents two active loans for the same copy. Fine rates are stored as an immutable snapshot on each loan.
- Fine days are calendar-date based. Returned overdue loans use return date as the calculation cutoff; unpaid fines can refresh during a scan unless an adjustment history exists.
- The `.classpath` Eclipse metadata selects JavaSE-25, while the tested/documented command-line compile target is Java 17. The direct `javac --release 17` workflow above avoids relying on that Eclipse setting.