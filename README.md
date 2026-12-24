# Library Management System

A Java 17 library application using JDBC and PostgreSQL. Business rules live in service classes; DAOs perform transactional database operations. Passwords are hashed with Argon2id through the vendored Bouncy Castle library.

## Requirements

- JDK 17 or later
- PostgreSQL
- The JDBC and Bouncy Castle JARs already present in `lib/`

## Database setup

Run the following from the repository root for either a fresh database or an earlier version of this schema:

```sh
createdb lmsdb
psql -d lmsdb -f database/schema.sql
```

If the database already exists, omit `createdb` and apply `database/schema.sql` directly. The script creates or upgrades tables and constraints, preserves existing fine-rate values as per-loan snapshots, and stops if duplicate fines prevent enforcing one fine per loan.

After setup, `psql -d lmsdb -c '\dt'` lists the application tables. Exercise a checkout and return through the CLI; confirm the loan, fine, payment, and adjustment-history rows in PostgreSQL.

## Local database configuration

Copy `database/local.properties.example` to `database/local.properties` and set `db.url`, `db.user`, and `db.password` for the local PostgreSQL instance. The real properties file is ignored by Git; do not commit credentials. The application loads this path relative to the repository root.

## Compile and run

```sh
mkdir -p bin
javac --release 17 -cp "lib/*" -d bin $(find src -name '*.java')
java -cp "bin:lib/*" library.Main
```

The CLI starts with public book/category browsing and sign-in. Active staff/admin accounts can manage catalog records, register members, process checkout/returns, and manage fines. Administrators can provision staff/admin accounts. On a fresh database, run `java -cp "bin:lib/*" library.Main --bootstrap-admin` to create the first administrator; the transactional bootstrap refuses to run once any user account exists.

Loan periods and the default fine rate are application defaults in `library.utils.LibrarySettings`. The checkout operation can override the default daily rate; the loan stores the snapshot. Fines are calculated on overdue returns or by staff/admin overdue scans. Fine adjustments and payments are recorded transactionally.

## Validation status

Java source compiles with `--release 17`. Database integration requires a configured local PostgreSQL instance; apply `database/schema.sql` before launching the application.