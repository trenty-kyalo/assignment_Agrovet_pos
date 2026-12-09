
-- =====================================================
-- NDAGANI AGROVET POS
-- Database schema - ACSC 332 CAT 1
-- MariaDB 11
-- =====================================================

CREATE DATABASE IF NOT EXISTS ndagani_pos
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_uca1400_ai_ci;

-- =====================================================
-- DATABASE USER AND PRIVILEGES
-- =====================================================

CREATE USER IF NOT EXISTS 'agrovet'@'localhost'
IDENTIFIED BY 'REPLACE_WITH_A_STRONG_LOCAL_PASSWORD';

GRANT ALL PRIVILEGES ON ndagani_pos.*
TO 'agrovet'@'localhost';

USE ndagani_pos;

-- =====================================================
-- 1. USERS
-- =====================================================

CREATE TABLE IF NOT EXISTS Users (
    user_id INT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(50) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    role ENUM('ADMIN', 'SUPERVISOR', 'CASHIER') NOT NULL,
    is_active TINYINT(1) NOT NULL DEFAULT 1,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB;

-- =====================================================
-- 2. PRODUCTS
-- =====================================================

CREATE TABLE IF NOT EXISTS Products (
    product_id INT AUTO_INCREMENT PRIMARY KEY,
    product_name VARCHAR(100) NOT NULL,
    category VARCHAR(80) NOT NULL,
    price DECIMAL(10,2) NOT NULL,
    stock_quantity INT NOT NULL DEFAULT 0,
    reorder_level INT NOT NULL DEFAULT 10,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT chk_product_price CHECK (price >= 0),
    CONSTRAINT chk_product_stock CHECK (stock_quantity >= 0),
    CONSTRAINT chk_reorder_level CHECK (reorder_level >= 0)
) ENGINE=InnoDB;

-- =====================================================
-- 3. SALES
-- =====================================================

CREATE TABLE IF NOT EXISTS Sales (
    sale_id INT AUTO_INCREMENT PRIMARY KEY,
    user_id INT NOT NULL,
    sale_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    payment_method ENUM('CASH', 'MPESA') NOT NULL,
    mpesa_code VARCHAR(50) DEFAULT NULL,
    total_amount DECIMAL(10,2) NOT NULL,

    INDEX fk_sales_user (user_id),

    CONSTRAINT fk_sales_user
        FOREIGN KEY (user_id)
        REFERENCES Users(user_id),

    CONSTRAINT chk_sale_total CHECK (total_amount >= 0)
) ENGINE=InnoDB;

-- =====================================================
-- 4. SALE ITEMS
-- =====================================================

CREATE TABLE IF NOT EXISTS Sale_Items (
    sale_id INT NOT NULL,
    product_id INT NOT NULL,
    quantity INT NOT NULL,
    unit_price DECIMAL(10,2) NOT NULL,
    line_total DECIMAL(10,2) NOT NULL,

    PRIMARY KEY (sale_id, product_id),

    INDEX fk_sale_items_product (product_id),

    CONSTRAINT fk_sale_items_product
        FOREIGN KEY (product_id)
        REFERENCES Products(product_id),

    CONSTRAINT fk_sale_items_sale
        FOREIGN KEY (sale_id)
        REFERENCES Sales(sale_id),

    CONSTRAINT chk_item_quantity CHECK (quantity > 0),
    CONSTRAINT chk_item_price CHECK (unit_price >= 0),
    CONSTRAINT chk_line_total CHECK (line_total >= 0)
) ENGINE=InnoDB;

-- =====================================================
-- 5. SAMPLE PRODUCTS
-- At least 15 products across 4 categories
-- Existing products with matching names are skipped.
-- =====================================================

INSERT INTO Products
    (product_name, category, price, stock_quantity, reorder_level)

SELECT sample.product_name,
       sample.category,
       sample.price,
       sample.stock_quantity,
       sample.reorder_level
FROM (
    SELECT 'DAP Fertilizer' AS product_name,
           'Fertilizers' AS category,
           4200.00 AS price, 50 AS stock_quantity, 10 AS reorder_level

    UNION ALL SELECT 'NPK Fertilizer', 'Fertilizers', 3800.00, 40, 10
    UNION ALL SELECT 'CAN Fertilizer', 'Fertilizers', 3200.00, 35, 10
    UNION ALL SELECT 'Urea Fertilizer', 'Fertilizers', 4000.00, 30, 8
    UNION ALL SELECT 'Compost Manure', 'Fertilizers', 800.00, 60, 15

    UNION ALL SELECT 'Maize Seeds', 'Seeds', 500.00, 100, 20
    UNION ALL SELECT 'Bean Seeds', 'Seeds', 350.00, 80, 15
    UNION ALL SELECT 'Tomato Seeds', 'Seeds', 250.00, 70, 15
    UNION ALL SELECT 'Kale Seeds', 'Seeds', 150.00, 90, 20
    UNION ALL SELECT 'Hybrid Maize Seeds', 'Seeds', 750.00, 45, 10

    UNION ALL SELECT 'Poultry Feed', 'Animal Feeds', 2800.00, 40, 10
    UNION ALL SELECT 'Dairy Meal', 'Animal Feeds', 2600.00, 35, 10
    UNION ALL SELECT 'Calf Starter', 'Animal Feeds', 2400.00, 25, 8
    UNION ALL SELECT 'Layers Mash', 'Animal Feeds', 3000.00, 30, 10

    UNION ALL SELECT 'Tick Control Dip', 'Animal Health', 1200.00, 25, 5
    UNION ALL SELECT 'Multivitamin Supplement', 'Animal Health', 650.00, 40, 10
) AS sample

WHERE NOT EXISTS (
    SELECT 1
    FROM Products existing
    WHERE existing.product_name = sample.product_name
);

-- =====================================================
-- 6. APPLICATION USERS (PBKDF2-HMAC-SHA256 SALTED HASHES)
-- One user per role: ADMIN, SUPERVISOR, CASHIER
-- =====================================================

INSERT INTO Users (username, password_hash, role, is_active)
SELECT defaults.username, defaults.password_hash, defaults.role, defaults.is_active
FROM (
    SELECT 'admin' AS username,
           'PBKDF2$65536$VLRYy/OBGUXxcS/V7m/uCw==$OcA5twyyxTzBQxA2Q9bmzJHJ6VjTaNdx8gmB9rcG5Tk=' AS password_hash,
           'ADMIN' AS role,
           1 AS is_active
    UNION ALL
    SELECT 'supervisor',
           'PBKDF2$65536$5V47l1FjseVOvr+bkIOjBQ==$GKtgcbbXNeAbOjZaTT9mEmEVPqIkoWMYn33U2PE1szE=',
           'SUPERVISOR',
           1
    UNION ALL
    SELECT 'cashier',
           'PBKDF2$65536$NOPrWf7DgixmhNybWs6atA==$HAshA3shWvFyRoZ00HQoRtWwOuphL/TF1UEka21PsSw=',
           'CASHIER',
           1
) AS defaults
WHERE NOT EXISTS (
    SELECT 1
    FROM Users existing
    WHERE existing.username = defaults.username
);
