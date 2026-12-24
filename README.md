# Library Management System GUI

This is a system with a Graphical interface built over the CLI project from last time.

## Team Members

The team responsible for building and preparing this system and presentation.

1. Ren Ridadona
2. Hy Sambor
3. Riev Chansothearak
4. Yon Bunyong
5. Tola Somethea

## Table of Contents (Subject to Change)

- [Overview](#overview)
- [Current Features](#current-features)
- [Technology and Requirements](#technology-and-requirements)
- [Project Structure](#project-structure)
- [Architecture and Responsibilities](#architecture-and-responsibilities)
- [Class Relationships](#class-relationships)
- [Business Rules](#business-rules)
- [Data Storage](#data-storage)

## Overview

The application is started by `library.Main`. It creates a `StudentRegistryService` and a `LibraryService`, connects the services to each other, and starts the console menu through `LibraryService.run()`.

The code is organized into models, services, repositories(DAO), console UI, utilities, and a shared checked exception. The repositories coordinate access to the model objects; `FileManager` reads and writes the text data files.

## Current Features

The supplied source contains operations for:

- Adding, updating, searching, and listing books.
- Registering students and hiring staff.
- Listing students and staff.
- Borrowing a book and recording the borrower, staff lender, loan date, and due date.
- Returning a borrowed book.
- Listing loan transactions, pending loans, and overdue loans.
- Loading and saving books, students, users, and loans using text files.
- Validating common user input through `Validator` and reporting business-rule errors through `LibraryException`.

The exact menu prompts and available choices are implemented in `src/library/ui/MainMenu.java`.

## Technology and Requirements

- Java (the source uses modern Java language features, including switch expressions and pattern matching for `instanceof`; use a recent JDK such as JDK 17 or later).
- Terminal, VS Code, or another Java IDE.
- PostgreSQL JDBC 42.7.15 and Bouncy Castle `bcprov-jdk18on` 1.87 JARs are stored in `lib/`; include `lib/*` on Java compile and runtime classpaths. Bouncy Castle provides the service layer's Argon2id password hashing.

Check the installed JDK:

```bash
java -version
javac -version
```

## Project Structure

```text
Library-Management-System/
├── src/
│   └── library/
│       ├── Main.java
│       ├── exception/
│       │   └── LibraryException.java
│       ├── model/
│       │   ├── Book.java
│       │   ├── Library.java
│       │   ├── LoanTransaction.java
│       │   ├── Staff.java
│       │   ├── Student.java
│       │   ├── StudentRegistry.java
│       │   └── User.java
│       ├── repository/
│       │   ├── LibraryRepository.java
│       │   └── StudentRegistryRepository.java
│       ├── service/
│       │   ├── LibraryService.java
│       │   └── StudentRegistryService.java
│       ├── ui/
│       │   ├── MainMenu.java
│       │   └── TablePrinter.java
│       ├── util/
│       │   ├── FileManager.java
│       │   └── Validator.java
│       └── storage/
│           ├── books.txt
│           ├── loans.txt
│           ├── students.txt
│           └── users.txt
├── bin/
├── .gitignore
└── README.md
```

## Architecture and Responsibilities

<img src="image.png">

### Details of each layer

| Layer / package | Classes | Responsibility |
|---|---|---|
| Entry point | `library.Main` | Creates and connects the application services, then starts the menu. |
| Model | `library.model.*` | Represents library data and domain concepts. |
| Service | `library.service.*` | Coordinates use cases and applies application/business rules. |
| Repository | `library.repository.*` | Provides access to model data and delegates persistence to `FileManager`. |
| UI | `library.ui.*` | Handles console interaction and tabular output. |
| Utility | `library.util.*` | Input validation and text-file persistence. |
| Exception | `library.exception.LibraryException` | Represents expected validation and business-rule failures. |

### Main execution flow

1. `Main` creates `StudentRegistryService` and `LibraryService`.
2. `Main` connects them using `registry.setLibrary(library)` and `library.setRegistry(registry)`.
3. `LibraryService.run()` creates and starts `MainMenu`.
4. Menu actions call service methods.
5. Services delegate data operations to repositories.
6. Repositories work with model objects and use `FileManager` for persistence.

## Class Relationships

### Inheritance

`Student` and `Staff` extend the abstract `User` class.

- `User` contains shared identity and contact fields: ID, name, gender, age, and phone.
- `Student` adds course and study year, and currently defines a 7-day loan period and a maximum of 3 active loans.
- `Staff` adds hire date, position, and salary, and currently defines a 14-day loan period and a maximum of 5 active loans.

```mermaid
classDiagram
    User <|-- Student
    User <|-- Staff
```

### Associations and object references

- `Library` owns collections of `Book`, `User`, and `LoanTransaction` model objects.
- `StudentRegistry` owns a collection of `Student` records.
- `LoanTransaction` refers to a `Book`, a borrowing `User`, and an assigned `Staff` lender.

```mermaid
classDiagram
    class Library {
      -List~Book~ books
      -List~User~ users
      -List~LoanTransaction~ transactions
    }
    class StudentRegistry {
      -List~Student~ students
    }
    class LoanTransaction {
      -Book bookLoan
      -User borrower
      -Staff assignedLender
      -LocalDate dateLoaned
      -LocalDate dateDue
      -LocalDate dateReturned
    }
    Library "1" o-- "0..*" Book : manages
    Library "1" o-- "0..*" User : registers
    Library "1" o-- "0..*" LoanTransaction : records
    StudentRegistry "1" o-- "0..*" Student : registers
    LoanTransaction "0..*" --> "1" Book : concerns
    LoanTransaction "0..*" --> "1" User : borrower
    LoanTransaction "0..*" --> "1" Staff : processed by
    User <|-- Student
    User <|-- Staff
```

The multiplicities express the intended domain model: a library can manage zero or many books, users, and transactions; each transaction must refer to one book, one borrower, and one staff lender. The code should enforce these constraints whenever transactions are created or loaded.

### Service and repository relationships

`LibraryService` uses `LibraryRepository`, and `StudentRegistryService` uses `StudentRegistryRepository`. These are collaborator relationships, not inheritance relationships. The two services also hold references to one another so that student registration and library-user registration can be coordinated.

```mermaid
classDiagram
    LibraryService --> LibraryRepository : delegates to
    StudentRegistryService --> StudentRegistryRepository : delegates to
    LibraryRepository --> Library : manages
    StudentRegistryRepository --> StudentRegistry : manages
    LibraryService --> StudentRegistryService : coordinates with
    StudentRegistryService --> LibraryService : coordinates with
```

## Business Rules

The following rules are explicitly represented in the source:

| Rule | Implementation |
|---|---|
| Student loan duration | `Student.getLoanPeriod()` returns 7 days. |
| Student active-loan limit | `Student.getMaxBooks()` returns 3. |
| Staff loan duration | `Staff.getLoanPeriod()` returns 14 days. |
| Staff active-loan limit | `Staff.getMaxBooks()` returns 5. |
| Loan status | A transaction is `RETURNED` when it has a return date; otherwise it can be `OVERDUE` or `BORROWED`. |
| Late days | `LoanTransaction.getDaysLate()` calculates days after the due date, using the return date or today's date. |
| Late Fees | `LoanTransaction.getLateFee()` uses `LoanTransaction.getDaysLate()` to calculate the fee for a late return by the rate set when creating the loan.|
| Text-file delimiter | `Validator.text()` rejects pipe characters and line breaks because persistence uses pipe-delimited records. |
| Person names | `Validator.name()` accepts letters, spaces, dots, hyphens, and apostrophes. |
| Phone numbers | `Validator.phone()` accepts 8–15 digits, optionally prefixed by `+`, after removing spaces and hyphens. |

## Data Storage

`FileManager` currently defines its storage directory as:

```java
private static final Path STORAGE = Path.of("src/library/storage");
```

Therefore, when running from the project root, the application reads and writes these files:

- `src/library/storage/books.txt`
- `src/library/storage/students.txt`
- `src/library/storage/users.txt`
- `src/library/storage/loans.txt`