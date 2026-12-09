# Ndagani Agrovet POS — ACSC 332 CAT 1

A multi-module Java 25 desktop Point-of-Sale and Back-Office system built with **JavaFX 25**, **Swing**, **MariaDB JDBC**, and **Java RMI** for **Ndagani Agrovet**.

## Architecture Overview

```text
+-----------------------------------------------------------------------+
|                         CLIENT APPLICATIONS                           |
|                                                                       |
|  +-------------------------------+   +-----------------------------+  |
|  |   JavaFX POS (PosApp/MVVM)    |   |  Swing Back-Office          |  |
|  |   - login.fxml + LoginCtrl    |   |  (BackOfficeApp / JFrame)   |  |
|  |   - pos.fxml + PosController  |   |  - GridBagLayout / Border   |  |
|  |   - PosViewModel / Task       |   |  - JTable + Custom Render   |  |
|  |   - Payment / Receipt         |   |  - SwingWorker + Progress   |  |
|  +---------------+---------------+   +--------------+--------------+  |
|                  |                                  |                 |
|                  +----------------+-----------------+                 |
|                                   |                                   |
|                                   v                                   |
|  +-----------------------------------------------------------------+  |
|  |                 DAO & Security Layer (JDBC)                     |  |
|  |  UserDAO / ProductDAO / SalesDAO (+ *DAOimpl, PreparedStatement)|  |
|  |  Databaseconnection + PasswordUtil (PBKDF2-HMAC-SHA256)         |  |
|  +--------------------------------+--------------------------------+  |
+-----------------------------------|-----------------------------------+
                                    | JDBC (localhost:3306)
                                    v
                       +-------------------------+
                       |   MariaDB 11 (InnoDB)   |
                       |   Database: ndagani_pos |
                       |   Users, Products,      |
                       |   Sales, Sale_Items     |
                       +-------------------------+

         Java RMI (TCP Port 1099, HeadOfficeService)
  JavaFX POS (PosViewModel) <====================> HeadOfficeServer
   - getPriceUpdates()                             (HeadOfficeServiceImpl)
   - submitDailyTotal(branch, date, total)
```

## Package Structure

- `com.ndagani.pos.config` — `Databaseconnection` (loads `db.properties`) and `PasswordUtil` (PBKDF2-HMAC-SHA256 salted password hashing).
- `com.ndagani.pos.model` — Domain POJOs (`User`, `Product`, `Sale`, `SaleItem`, and daily sales report projections).
- `com.ndagani.pos.dao` — Interfaces (`UserDAO`, `ProductDAO`, `SalesDAO`), JDBC `PreparedStatement` implementations (`UserDAOimpl`, `ProductDAOimpl`, `SalesDAOimpl`), and `InsufficientStockException`.
- `com.ndagani.pos.payment` — Abstract `Payment`, `CashPayment`, `MpesaPayment`, and immutable `Receipt`.
- `com.ndagani.pos.viewmodel` — JavaFX MVVM layer (`LoginViewModel`, `PosViewModel`, `CartItem`).
- `com.ndagani.pos.view` — JavaFX FXML screens, `LoginController`, `PosController`, `PosApp`, and `PosLauncher`.
- `com.ndagani.pos.backoffice` — Swing `BackOfficeApp` (`JFrame`, `JMenuBar`, `GridBagLayout` inside `BorderLayout`, `JTable` custom renderers, `SwingWorker` + `JProgressBar`).
- `com.ndagani.pos.rmi` — `HeadOfficeService` remote interface, `HeadOfficeServiceImpl`, `HeadOfficeServer`, and immutable `Serializable` `PriceUpdate`.

## Setup Instructions

### 1. Prerequisites
- JDK 25
- Maven 3.9+
- MariaDB 11.x

### 2. Database Configuration
1. Replace the local database-user password placeholder in `schema.sql`, then run the script to create the `ndagani_pos` database, tables, sample products, and role accounts.
2. Copy `src/main/resources/db.properties.example` to `src/main/resources/db.properties` and set `db.url`, `db.username`, and `db.password` to match your local MariaDB setup. The real `db.properties` is ignored by Git; never commit production credentials.

### 3. Build and Run Tests
```bash
mvn test
```

### 4. Running All Three Programs
Build the classpath once (or run directly from VS Code's Java extension):
```bash
mvn -q compile dependency:build-classpath -Dmdep.outputFile=/tmp/ndagani_cp.txt
```

1. **Program 1 — Head Office RMI Server (Port 1099):**
   ```bash
   java -cp "target/classes:$(cat /tmp/ndagani_cp.txt)" com.ndagani.pos.rmi.HeadOfficeServer
   ```
2. **Program 2 — JavaFX Point of Sale (`PosApp`):**
   ```bash
   mvn javafx:run
   ```
   *(Or run `com.ndagani.pos.view.PosLauncher` from VS Code.)*
3. **Program 3 — Swing Back-Office (`BackOfficeApp`):**
   Can be opened from the POS **Back Office** menu when logged in as `ADMIN`, or launched standalone:
   ```bash
   java -cp "target/classes:$(cat /tmp/ndagani_cp.txt)" com.ndagani.pos.backoffice.BackOfficeApp
   ```

### 5. Generating Javadocs
```bash
mvn javadoc:javadoc
```

## Hibernate/JPA vs. Plain JDBC Comparison

This project intentionally uses **plain JDBC** with the DAO pattern rather than **Hibernate/JPA**. Understanding the trade-offs is key for the architecture defense:

| Aspect | Plain JDBC (Used Here) | Hibernate / JPA (ORM) |
|---|---|---|
| **Control over SQL** | Full, explicit SQL in `PreparedStatement` (e.g., `SELECT ... FOR UPDATE`, atomic conditional `UPDATE`, custom `GROUP BY` daily report). | JPQL/Criteria generates SQL automatically; fine-tuning locking or bulk queries still requires native SQL or hints. |
| **Transaction Management** | Explicit `conn.setAutoCommit(false)`, `conn.commit()`, and `conn.rollback()` in `SalesDAOimpl.saveSale()`. | Managed declaratively via `EntityTransaction` or `@Transactional` with dirty-checking and persistence context caching. |
| **Boilerplate & Mapping** | Requires manual `ResultSet` mapping (`mapProduct`, `mapUser`) and explicit resource closing (`try-with-resources`). | Eliminates manual `ResultSet` mapping using `@Entity`, `@Column`, `@ManyToOne` annotations. |
| **Dependencies & Footprint** | Zero extra runtime frameworks beyond `mariadb-java-client` — fast startup and easy to trace line by line. | Pulls in Hibernate core, bytecode enhancement/proxies, Jakarta Persistence API, and configuration (`persistence.xml`). |
| **When to Choose Each** | Best for learning core relational/transaction mechanics, small desktop apps, and performance-critical SQL paths. | Best for large enterprise systems with dozens of interconnected entities, complex object graphs, and frequent schema evolution. |
