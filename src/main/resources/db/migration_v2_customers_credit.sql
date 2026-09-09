-- ============================================================
-- StockCeram Pro — Migration V2
-- Run this script once against stockceram_db BEFORE restarting
-- the application, OR let Hibernate auto-create via ddl-auto=update.
-- ============================================================

-- Sequences
CREATE SEQUENCE IF NOT EXISTS seq_customers       START 1 INCREMENT 1;
CREATE SEQUENCE IF NOT EXISTS seq_credit_payments START 1 INCREMENT 1;

-- ── CUSTOMERS ──────────────────────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS customers (
    id                     BIGINT        DEFAULT nextval('seq_customers') PRIMARY KEY,
    name                   VARCHAR(150)  NOT NULL,
    phone                  VARCHAR(20)   UNIQUE,
    email                  VARCHAR(100),
    address                VARCHAR(200),
    default_margin_percent NUMERIC(5,2),       -- per-customer profit margin %
    total_debt             NUMERIC(12,2) NOT NULL DEFAULT 0,
    active                 BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at             TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at             TIMESTAMP,
    created_by             VARCHAR(100),
    updated_by             VARCHAR(100)
);
CREATE INDEX IF NOT EXISTS idx_customers_phone ON customers(phone);
CREATE INDEX IF NOT EXISTS idx_customers_name  ON customers(name);

-- ── ALTER SALES: add customer_id + remaining_amount ────────────────────────
ALTER TABLE sales
    ADD COLUMN IF NOT EXISTS customer_id      BIGINT REFERENCES customers(id) ON DELETE SET NULL,
    ADD COLUMN IF NOT EXISTS remaining_amount NUMERIC(12,2) NOT NULL DEFAULT 0;

CREATE INDEX IF NOT EXISTS idx_sales_customer ON sales(customer_id);

-- ── CREDIT PAYMENTS ────────────────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS credit_payments (
    id               BIGINT        DEFAULT nextval('seq_credit_payments') PRIMARY KEY,
    sale_id          BIGINT        NOT NULL REFERENCES sales(id) ON DELETE CASCADE,
    amount_paid      NUMERIC(12,2) NOT NULL CHECK (amount_paid > 0),
    remaining_after  NUMERIC(12,2) NOT NULL CHECK (remaining_after >= 0),
    payment_date     TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    notes            VARCHAR(255),
    created_at       TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at       TIMESTAMP,
    created_by       VARCHAR(100),
    updated_by       VARCHAR(100)
);
CREATE INDEX IF NOT EXISTS idx_credit_sale ON credit_payments(sale_id);

-- ── GRANTS ─────────────────────────────────────────────────────────────────
GRANT ALL ON TABLE   customers, credit_payments              TO stockceram_user;
GRANT ALL ON SEQUENCE seq_customers, seq_credit_payments     TO stockceram_user;
