# Project Package Structure

This document describes the complete source, resource, database, build, and configuration structure of the Library Management System.

## Repository layout

```text
.
├── pom.xml
├── README.md
├── PROJECT_STRUCTURE.md
├── Library_Management_System.iml
├── .gitignore
├── .vscode/
│   ├── launch.json
│   └── settings.json
├── .idea/
│   ├── .gitignore
│   ├── compiler.xml
│   ├── encodings.xml
│   ├── jarRepositories.xml
│   ├── misc.xml
│   ├── modules.xml
│   ├── vcs.xml
│   └── workspace.xml
├── database/
│   ├── schema.sql
│   ├── data.sql
│   ├── local.properties.example
│   └── local.properties             # Local-only credentials; ignored by Git
├── src/
│   ├── main/
│   │   ├── java/
│   │   │   └── main/java/library/
│   │   └── resources/
│   │       └── library/
│   └── out/                          # IDE build output (ignored)
├── bin/                              # Local compiled classes (ignored)
└── target/                           # Maven build output (ignored)
```

## Java packages

The Maven compiler is configured with `src` as the source directory, while Java source files declare the package hierarchy `main.java.library`. The filesystem path for that package is `src/main/java/library`.

```text
src/main/java/library/
├── Main.java
├── daos/
│   ├── JdbcBookCopyDao.java
│   ├── JdbcBookDao.java
│   ├── JdbcCategoryDao.java
│   ├── JdbcFineDao.java
│   ├── JdbcLoanDao.java
│   ├── JdbcMemberDao.java
│   ├── JdbcStaffDao.java
│   └── JdbcUserDao.java
├── exceptions/
│   └── LibraryException.java
├── interfaces/
│   ├── BookCopyDao.java
│   ├── BookDao.java
│   ├── CategoryDao.java
│   ├── CrudService.java
│   ├── FineDao.java
│   ├── LoanDao.java
│   ├── MemberDao.java
│   ├── StaffDao.java
│   └── UserDao.java
├── models/
│   ├── catalogs/
│   │   ├── Book.java
│   │   ├── BookCopy.java
│   │   ├── Category.java
│   │   └── CopyStatus.java
│   ├── loans/
│   │   ├── Fine.java
│   │   ├── FineAdjustment.java
│   │   ├── FineStatus.java
│   │   ├── Loan.java
│   │   ├── LoanStatus.java
│   │   └── PaymentMethod.java
│   └── users/
│       ├── Gender.java
│       ├── Member.java
│       ├── MemberStatus.java
│       ├── Role.java
│       ├── Staff.java
│       └── User.java
├── services/
│   ├── BookCopyService.java
│   ├── BookService.java
│   ├── CatalogAuthorization.java
│   ├── CategoryService.java
│   ├── FineService.java
│   ├── LoanService.java
│   ├── MemberService.java
│   ├── StaffService.java
│   └── UserService.java
├── uis/
│   ├── LibraryApplication.java
│   ├── MainMenu.java
│   ├── SwingLibraryApp.java
│   ├── TableContextMenus.java
│   ├── TablePrinter.java
│   ├── UiContext.java
│   ├── UiDialogs.java
│   ├── ViewLoader.java
│   └── controllers/
│       ├── DashboardController.java
│       ├── LoginFormController.java
│       ├── MainFormController.java
│       ├── books/
│       │   ├── BookController.java
│       │   ├── BookCopyController.java
│       │   ├── BookCopyFormController.java
│       │   ├── BookDetailsController.java
│       │   └── BookFormController.java
│       ├── categories/
│       │   ├── CategoryController.java
│       │   ├── CategoryDetailsController.java
│       │   └── CategoryFormController.java
│       ├── loans/
│       │   ├── BorrowingHistoryController.java
│       │   ├── CheckOutFormController.java
│       │   ├── LoanController.java
│       │   ├── LoanDetailsController.java
│       │   └── fines/
│       │       ├── FineAdjustmentController.java
│       │       ├── FineAdjustmentFormController.java
│       │       ├── FineController.java
│       │       └── FinePaymentMethodController.java
│       ├── profile/
│       │   ├── OwnPasswordResetFormController.java
│       │   └── UpdateOwnProfileFormController.java
│       └── users/
│           ├── members/
│           │   ├── MemberController.java
│           │   ├── MemberCreationController.java
│           │   └── MemberDetailsController.java
│           ├── shared/
│           │   └── PasswordResetFormController.java
│           └── staffs/
│               ├── StaffController.java
│               ├── StaffCreationController.java
│               └── StaffDetailsController.java
└── utils/
    ├── DatabaseConnection.java
    ├── DatabaseHelper.java
    ├── LibrarySettings.java
    ├── PasswordHasher.java
    └── Validator.java
```

## Package responsibilities

| Package | Responsibility |
|---|---|
| `main.java.library` | Application entry point; launches JavaFX. |
| `main.java.library.daos` | JDBC implementations, SQL operations, row mapping, locking, and transaction boundaries. |
| `main.java.library.exceptions` | Shared application exception type. |
| `main.java.library.interfaces` | DAO contracts and shared CRUD abstractions. |
| `main.java.library.models.catalogs` | Book, category, physical copy, and copy-state domain objects. |
| `main.java.library.models.loans` | Loan, fine, fine-adjustment, and circulation-state domain objects. |
| `main.java.library.models.users` | User, member, staff, and account-state domain objects. |
| `main.java.library.services` | Validation, authorization, business rules, and service-level orchestration. |
| `main.java.library.uis` | JavaFX application lifecycle, navigation, dialogs, view loading, and shared UI utilities. |
| `main.java.library.uis.controllers` | JavaFX controllers for application screens and workflows. |
| `main.java.library.utils` | Database configuration and transactions, password hashing, settings, and validation helpers. |

## JavaFX resources

```text
src/main/resources/library/
├── styles.css
└── uis/views/
    ├── DashboardView.fxml
    ├── LoginFormView.fxml
    ├── MainFormView.fxml
    ├── books/
    │   ├── BookCopyFormModal.fxml
    │   ├── BookCopyView.fxml
    │   ├── BookDetailsModal.fxml
    │   ├── BookFormModal.fxml
    │   └── BookView.fxml
    ├── categories/
    │   ├── CategoryDetailsView.fxml
    │   ├── CategoryFormModal.fxml
    │   └── CategoryView.fxml
    ├── loans/
    │   ├── BorrowingHistoryView.fxml
    │   ├── CheckOutFormModal.fxml
    │   ├── LoanDetailsModal.fxml
    │   ├── LoanView.fxml
    │   └── fines/
    │       ├── FineAdjustmentFormModal.fxml
    │       ├── FineAdjustmentView.fxml
    │       ├── FinePaymentMethodModal.fxml
    │       └── FineView.fxml
    ├── profile/
    │   ├── OwnPasswordResetFormModal.fxml
    │   └── UpdateOwnProfileFormModal.fxml
    └── users/
        ├── members/
        │   ├── MemberCreationModal.fxml
        │   ├── MemberDetailsModal.fxml
        │   └── MemberView.fxml
        ├── shared/
        │   └── PasswordResetFormModal.fxml
        └── staffs/
            ├── StaffCreationModal.fxml
            ├── StaffDetailsModal.fxml
            └── StaffView.fxml
```

## Database files

- `database/schema.sql` defines and upgrades PostgreSQL tables, constraints, triggers, indexes, and circulation rules.
- `database/data.sql` optionally imports the repeatable 1,000-book demonstration catalog.
- `database/local.properties.example` provides the JDBC configuration template.
- `database/local.properties` contains machine-specific credentials and is excluded by `.gitignore`.

## Architecture flow

```text
JavaFX View (FXML)
        |
        v
FXML Controller -> Service -> DAO -> PostgreSQL
                      |
                      v
                    Model
```

The UI package loads FXML views and delegates operations to services. Services validate and authorize operations. DAO implementations execute JDBC SQL and convert result sets into model objects. The database schema remains the source of truth for relational constraints and many circulation invariants.
