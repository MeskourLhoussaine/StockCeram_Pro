-- ============================================================
-- StockCeram Pro - PostgreSQL Database Schema
-- Version: 1.0.0
-- Database: stockceram_db
-- ============================================================

-- Create database (run as superuser)
-- CREATE DATABASE stockceram_db
--     WITH ENCODING = 'UTF8'
--     LC_COLLATE = 'fr_MA.UTF-8'
--     LC_CTYPE = 'fr_MA.UTF-8'
--     TEMPLATE = template0;

-- CREATE USER stockceram_user WITH PASSWORD 'stockceram_pass';
-- GRANT ALL PRIVILEGES ON DATABASE stockceram_db TO stockceram_user;

-- Connect to stockceram_db then run the following:

-- ============================================================
-- SEQUENCES
-- ============================================================
CREATE SEQUENCE IF NOT EXISTS seq_users        START 1 INCREMENT 1;
CREATE SEQUENCE IF NOT EXISTS seq_suppliers    START 1 INCREMENT 1;
CREATE SEQUENCE IF NOT EXISTS seq_products     START 1 INCREMENT 1;
CREATE SEQUENCE IF NOT EXISTS seq_sales        START 1 INCREMENT 1;
CREATE SEQUENCE IF NOT EXISTS seq_sale_items   START 1 INCREMENT 1;
CREATE SEQUENCE IF NOT EXISTS seq_stock_movements START 1 INCREMENT 1;

-- ============================================================
-- USERS TABLE
-- ============================================================
CREATE TABLE IF NOT EXISTS users (
    id          BIGINT          DEFAULT nextval('seq_users') PRIMARY KEY,
    username    VARCHAR(50)     NOT NULL UNIQUE,
    password    VARCHAR(255)    NOT NULL,
    full_name   VARCHAR(100)    NOT NULL,
    email       VARCHAR(100),
    phone       VARCHAR(20),
    enabled     BOOLEAN         NOT NULL DEFAULT TRUE,
    role        VARCHAR(20)     NOT NULL CHECK (role IN ('ADMIN', 'CASHIER')),
    created_at  TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP,
    created_by  VARCHAR(100),
    updated_by  VARCHAR(100)
);

CREATE INDEX idx_users_username ON users(username);
CREATE INDEX idx_users_role     ON users(role);

COMMENT ON TABLE users IS 'Application users with role-based access';
COMMENT ON COLUMN users.role IS 'ADMIN: full access, CASHIER: sales and stock viewing';

-- ============================================================
-- SUPPLIERS TABLE
-- ============================================================
CREATE TABLE IF NOT EXISTS suppliers (
    id              BIGINT          DEFAULT nextval('seq_suppliers') PRIMARY KEY,
    code            VARCHAR(20)     NOT NULL UNIQUE,
    name            VARCHAR(100)    NOT NULL,
    address         VARCHAR(200),
    phone           VARCHAR(20),
    fax             VARCHAR(20),
    email           VARCHAR(100),
    contact_person  VARCHAR(100),
    ice             VARCHAR(50),    -- Identifiant Commun de l'Entreprise
    rc              VARCHAR(50),    -- Registre de Commerce
    notes           TEXT,
    active          BOOLEAN         NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP,
    created_by      VARCHAR(100),
    updated_by      VARCHAR(100)
);

CREATE INDEX idx_suppliers_code   ON suppliers(code);
CREATE INDEX idx_suppliers_active ON suppliers(active);

-- ============================================================
-- PRODUCTS TABLE
-- ============================================================
CREATE TABLE IF NOT EXISTS products (
    id                  BIGINT          DEFAULT nextval('seq_products') PRIMARY KEY,
    reference           VARCHAR(50)     NOT NULL UNIQUE,
    name                VARCHAR(150)    NOT NULL,
    description         TEXT,
    category            VARCHAR(50)     NOT NULL,
    purchase_price      NUMERIC(12,2)   NOT NULL CHECK (purchase_price >= 0),
    selling_price       NUMERIC(12,2)   NOT NULL CHECK (selling_price >= 0),
    quantity_in_stock   NUMERIC(15,3)   NOT NULL DEFAULT 0 CHECK (quantity_in_stock >= 0),
    unit_type           VARCHAR(20)     NOT NULL,
    minimum_stock_alert NUMERIC(15,3)   NOT NULL DEFAULT 0,
    supplier_reference  VARCHAR(100),
    brand               VARCHAR(50),
    color               VARCHAR(50),
    dimensions          VARCHAR(100),
    image_url           VARCHAR(200),
    active              BOOLEAN         NOT NULL DEFAULT TRUE,
    supplier_id         BIGINT          REFERENCES suppliers(id) ON DELETE SET NULL,
    created_at          TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          TIMESTAMP,
    created_by          VARCHAR(100),
    updated_by          VARCHAR(100),

    CONSTRAINT chk_product_category CHECK (category IN (
        'CARRELAGE_SOL', 'CARRELAGE_MUR', 'SANITAIRE', 'ROBINETTERIE',
        'ACCESSOIRES_SALLE_BAIN', 'CIMENT_COLLE', 'DECORATION',
        'MATERIAU_CONSTRUCTION', 'AUTRE'
    )),
    CONSTRAINT chk_product_unit CHECK (unit_type IN (
        'M2', 'ML', 'CARTON', 'PIECE', 'KG', 'SAC', 'LITRE'
    ))
);

CREATE INDEX idx_products_reference ON products(reference);
CREATE INDEX idx_products_category  ON products(category);
CREATE INDEX idx_products_supplier  ON products(supplier_id);
CREATE INDEX idx_products_active    ON products(active);
CREATE INDEX idx_products_low_stock ON products(quantity_in_stock, minimum_stock_alert)
    WHERE active = TRUE;

-- ============================================================
-- SALES TABLE (Invoice Header)
-- ============================================================
CREATE TABLE IF NOT EXISTS sales (
    id              BIGINT          DEFAULT nextval('seq_sales') PRIMARY KEY,
    invoice_number  VARCHAR(30)     NOT NULL UNIQUE,
    sale_date       TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    cashier_id      BIGINT          NOT NULL REFERENCES users(id),
    client_name     VARCHAR(150),
    client_phone    VARCHAR(20),
    subtotal        NUMERIC(12,2)   NOT NULL DEFAULT 0,
    discount_percent NUMERIC(5,2)   NOT NULL DEFAULT 0 CHECK (discount_percent BETWEEN 0 AND 100),
    discount_amount  NUMERIC(12,2)  NOT NULL DEFAULT 0,
    tax_percent     NUMERIC(5,2)    NOT NULL DEFAULT 20.00,
    tax_amount      NUMERIC(12,2)   NOT NULL DEFAULT 0,
    total_amount    NUMERIC(12,2)   NOT NULL DEFAULT 0,
    amount_paid     NUMERIC(12,2)   NOT NULL DEFAULT 0,
    change_amount   NUMERIC(12,2)   NOT NULL DEFAULT 0,
    payment_method  VARCHAR(20)     NOT NULL DEFAULT 'CASH',
    status          VARCHAR(20)     NOT NULL DEFAULT 'COMPLETED',
    notes           TEXT,
    created_at      TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP,
    created_by      VARCHAR(100),
    updated_by      VARCHAR(100),

    CONSTRAINT chk_sale_payment CHECK (payment_method IN (
        'CASH', 'CARD', 'CHEQUE', 'TRANSFER', 'CREDIT'
    )),
    CONSTRAINT chk_sale_status CHECK (status IN (
        'COMPLETED', 'CANCELLED', 'REFUNDED'
    ))
);

CREATE INDEX idx_sales_invoice_number ON sales(invoice_number);
CREATE INDEX idx_sales_date           ON sales(sale_date);
CREATE INDEX idx_sales_cashier        ON sales(cashier_id);
CREATE INDEX idx_sales_status         ON sales(status);
CREATE INDEX idx_sales_date_status    ON sales(sale_date, status);

-- ============================================================
-- SALE ITEMS TABLE (Invoice Lines)
-- ============================================================
CREATE TABLE IF NOT EXISTS sale_items (
    id                  BIGINT          DEFAULT nextval('seq_sale_items') PRIMARY KEY,
    sale_id             BIGINT          NOT NULL REFERENCES sales(id) ON DELETE CASCADE,
    product_id          BIGINT          NOT NULL REFERENCES products(id),
    product_name        VARCHAR(150)    NOT NULL,   -- snapshot
    product_reference   VARCHAR(50)     NOT NULL,   -- snapshot
    quantity            NUMERIC(15,3)   NOT NULL CHECK (quantity > 0),
    unit_price          NUMERIC(12,2)   NOT NULL CHECK (unit_price >= 0),
    discount_percent    NUMERIC(5,2)    NOT NULL DEFAULT 0,
    discount_amount     NUMERIC(12,2)   NOT NULL DEFAULT 0,
    line_total          NUMERIC(12,2)   NOT NULL DEFAULT 0,
    unit_type           VARCHAR(20)     NOT NULL,
    created_at          TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          TIMESTAMP,
    created_by          VARCHAR(100),
    updated_by          VARCHAR(100)
);

CREATE INDEX idx_sale_items_sale_id    ON sale_items(sale_id);
CREATE INDEX idx_sale_items_product_id ON sale_items(product_id);

-- ============================================================
-- STOCK MOVEMENTS TABLE (Audit Trail)
-- ============================================================
CREATE TABLE IF NOT EXISTS stock_movements (
    id              BIGINT          DEFAULT nextval('seq_stock_movements') PRIMARY KEY,
    product_id      BIGINT          NOT NULL REFERENCES products(id),
    movement_type   VARCHAR(30)     NOT NULL,
    quantity        NUMERIC(15,3)   NOT NULL,
    quantity_before NUMERIC(15,3)   NOT NULL,
    quantity_after  NUMERIC(15,3)   NOT NULL,
    movement_date   TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reference       VARCHAR(100),   -- e.g. invoice number
    reason          TEXT,
    performed_by    BIGINT          REFERENCES users(id),
    created_at      TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP,
    created_by      VARCHAR(100),
    updated_by      VARCHAR(100),

    CONSTRAINT chk_movement_type CHECK (movement_type IN (
        'SALE', 'PURCHASE', 'ADJUSTMENT_POSITIVE', 'ADJUSTMENT_NEGATIVE',
        'RETURN', 'LOSS'
    ))
);

CREATE INDEX idx_stock_mov_product ON stock_movements(product_id);
CREATE INDEX idx_stock_mov_date    ON stock_movements(movement_date);
CREATE INDEX idx_stock_mov_type    ON stock_movements(movement_type);

-- ============================================================
-- VIEWS
-- ============================================================

-- Product stock status view
CREATE OR REPLACE VIEW v_product_stock_status AS
SELECT
    p.id,
    p.reference,
    p.name,
    p.category,
    p.quantity_in_stock,
    p.minimum_stock_alert,
    p.unit_type,
    p.selling_price,
    s.name AS supplier_name,
    CASE
        WHEN p.quantity_in_stock = 0 THEN 'OUT_OF_STOCK'
        WHEN p.quantity_in_stock <= p.minimum_stock_alert THEN 'LOW_STOCK'
        ELSE 'NORMAL'
    END AS stock_status
FROM products p
LEFT JOIN suppliers s ON p.supplier_id = s.id
WHERE p.active = TRUE;

-- Daily sales summary view
CREATE OR REPLACE VIEW v_daily_sales_summary AS
SELECT
    DATE(sale_date) AS sale_day,
    COUNT(*)        AS total_sales,
    SUM(total_amount)   AS total_revenue,
    SUM(discount_amount) AS total_discounts,
    SUM(tax_amount)     AS total_tax,
    AVG(total_amount)   AS avg_sale_amount
FROM sales
WHERE status = 'COMPLETED'
GROUP BY DATE(sale_date)
ORDER BY sale_day DESC;

-- ============================================================
-- GRANT PERMISSIONS
-- ============================================================
GRANT ALL ON ALL TABLES    IN SCHEMA public TO stockceram_user;
GRANT ALL ON ALL SEQUENCES IN SCHEMA public TO stockceram_user;
GRANT EXECUTE ON ALL FUNCTIONS IN SCHEMA public TO stockceram_user;
