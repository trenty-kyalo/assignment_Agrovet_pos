# Ndagani Agrovet POS

Java 25 coursework desktop application for ACSC 332 CAT 1, with POS, Back Office, and Head Office RMI components built using JavaFX, Swing, MariaDB JDBC, and Java RMI.

## Features

- **JavaFX POS:** FXML login and checkout screens, product search, stock-aware cart validation, KES totals, and Cash/M-Pesa payment flows.
- **Atomic checkout:** sale headers, historical sale-item prices, line totals, and stock decrements are committed together by `SalesDAOimpl.saveSale()`. Insufficient stock or another transaction error rolls the sale back.
- **Authentication:** database-backed login with salted PBKDF2-HMAC-SHA256 password hashes and a 30-second lockout after three consecutive failed attempts.
- **Swing Back Office:** product create, update, and delete screens, plus a date-based product sales report showing quantity sold and amount earned using historical sale-item totals.
- **Background UI work:** JavaFX `Task` handles POS database work; Swing `SwingWorker` handles inventory and report work, including report progress and intermediate updates.
- **RMI demonstration:** a separate Head Office server returns sample price updates and receives branch daily sales totals.

## Architecture

```text
JavaFX POS (FXML + MVVM)                         Swing Back Office
 LoginController / PosController                  BackOfficeApp
 LoginViewModel / PosViewModel                    SwingWorker + JTable
          |                                               |
          +------------------ JDBC ----------------------+
                              |
                 MariaDB (Users, Products,
                    Sales, Sale_Items)

JavaFX POS <---------------- Java RMI ----------------> HeadOfficeServer
```

### Package layout

- `com.ndagani.pos.view` — JavaFX application entry points and FXML controllers.
- `com.ndagani.pos.viewmodel` — login and POS state, cart items, validation, and checkout orchestration.
- `com.ndagani.pos.model` — users, products, sales, receipts, and report projections.
- `com.ndagani.pos.payment` — polymorphic Cash and M-Pesa payment implementations.
- `com.ndagani.pos.dao` — JDBC DAOs for users, products, and sales.
- `com.ndagani.pos.backoffice` — Swing inventory UI and daily sales report worker.
- `com.ndagani.pos.rmi` — Head Office RMI service and sample implementation.
- `com.ndagani.pos.config` — database connection and password hashing utilities.
- `src/main/resources/fxml/` and `src/main/resources/css/` — JavaFX layouts and styles.

## Requirements

- JDK 25
- Maven 3.9+
- MariaDB 11.x

## Database setup

1. Copy the safe configuration template:

   ```bash
   cp src/main/resources/db.properties.example src/main/resources/db.properties
   ```

2. Edit the local `db.properties` values for your MariaDB URL, username, and password. The schema creates `agrovet@localhost` by default, so use that username and the same password unless you change the SQL setup. This file is ignored by Git; do not commit real credentials.
3. In `schema.sql`, replace the database-user password placeholder with a local password that matches the `db.properties` setting. Review the script, then run it with an administrative MariaDB account:

   ```bash
   mariadb -u root -p < schema.sql
   ```

   The script creates the `ndagani_pos` database and required tables, inserts sample products, and seeds one account for each role if those usernames do not already exist. If the `agrovet` database user already exists, make sure its password matches the local properties file. The schema contains salted password hashes, not plaintext application passwords.

`Databaseconnection` loads `/db.properties` from the application classpath. The repository includes only `db.properties.example`; the real local file is not tracked.

## Build and test

```bash
mvn test
```

DAO integration tests use the configured MariaDB database. They create temporary test fixtures and clean up those fixtures; they do not reset the database.

## Run the applications

### JavaFX POS

```bash
mvn javafx:run
```

The JavaFX Maven plugin launches `com.ndagani.pos.view.PosApp`, which opens the login screen. After authentication, POS features include product search, cart management, and checkout.

### Swing Back Office

Open it from the POS Back Office menu as an `ADMIN`, or launch it independently after compiling and creating a dependency classpath:

```bash
mvn -q compile dependency:build-classpath -Dmdep.outputFile=/tmp/ndagani_cp.txt
java -cp "target/classes:$(cat /tmp/ndagani_cp.txt)" com.ndagani.pos.backoffice.BackOfficeApp
```

In the **Daily Sales Report** tab, enter a date in `YYYY-MM-DD` format and select **Load Daily Sales**. The report aggregates each product across all transactions for that date, using `Sale_Items.quantity` and historical `Sale_Items.line_total`; products without sales are omitted.

### Head Office RMI server

Start the server before choosing **Sync Head Office** from the POS:

```bash
java -cp "target/classes:$(cat /tmp/ndagani_cp.txt)" com.ndagani.pos.rmi.HeadOfficeServer
```

The server binds `HeadOfficeService` on RMI port `1099`. This coursework implementation provides sample price updates and logs submitted daily totals in memory; it is a demonstration service, not a production head-office database.

## Project resources

- `schema.sql` — MariaDB schema and idempotent sample product/user seeding statements.
- `src/main/resources/db.properties.example` — placeholder database connection settings.
- `pom.xml` — Java 25 compiler, JavaFX 25.0.1, MariaDB JDBC driver, JUnit 5, and JavaFX launcher configuration.
