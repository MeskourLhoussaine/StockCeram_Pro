-- ============================================================
-- StockCeram Pro - Migration V2: Customers & Credit Payments
-- Run this script AFTER the initial schema.sql
-- ============================================================

-- ============================================================
-- SEQUENCES
-- ============================================================
CREATE SEQUENCE IF NOT EXISTS seq_customers        START 1 INCREMENT 1;
CREATE SEQUENCE IF NOT EXISTS seq_credit_payments  START 1 INCREMENT 1;

-- ============================================================
-- CUSTOMERS TABLE
-- Auto-registered when a sale is made with a phone number.
-- Phone is the deduplication key.
-- ============================================================
CREATE TABLE IF NOT EXISTS customers (
    id          BIGINT          DEFAULT nextval('seq_customers') PRIMARY KEY,
    name        VARCHAR(150)    NOT NULL,
    phone       VARCHAR(20)     UNIQUE,
    email       VARCHAR(100),
    address     VARCHAR(200),
    active      BOOLEAN         NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP,
    created_by  VARCHAR(100),
    updated_by  VARCHAR(100)
);

CREATE INDEX IF NOT EXISTS idx_customers_phone ON customers(phone);
CREATE INDEX IF NOT EXISTS idx_customers_name  ON customers(name);

COMMENT ON TABLE customers IS 'Customers auto-registered at first purchase (identified by phone).';

-- ============================================================
-- ALTER SALES TABLE: add customer_id + remaining_amount
-- ============================================================
ALTER TABLE sales
    ADD COLUMN IF NOT EXISTS customer_id      BIGINT REFERENCES customers(id) ON DELETE SET NULL,
    ADD COLUMN IF NOT EXISTS remaining_amount NUMERIC(12,2) NOT NULL DEFAULT 0;

CREATE INDEX IF NOT EXISTS idx_sales_customer ON sales(customer_id);

-- ============================================================
-- CREDIT PAYMENTS TABLE
-- Each row represents one payment instalment for a credit sale.
-- ============================================================
CREATE TABLE IF NOT EXISTS credit_payments (
    id               BIGINT          DEFAULT nextval('seq_credit_payments') PRIMARY KEY,
    sale_id          BIGINT          NOT NULL REFERENCES sales(id) ON DELETE CASCADE,
    amount_paid      NUMERIC(12,2)   NOT NULL CHECK (amount_paid > 0),
    remaining_amount NUMERIC(12,2)   NOT NULL CHECK (remaining_amount >= 0),
    payment_date     TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    notes            VARCHAR(255),
    created_at       TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at       TIMESTAMP,
    created_by       VARCHAR(100),
    updated_by       VARCHAR(100)
);

CREATE INDEX IF NOT EXISTS idx_credit_sale ON credit_payments(sale_id);

COMMENT ON TABLE credit_payments IS 'Instalment payments for credit sales. remaining_amount is the balance AFTER this payment.';

-- ============================================================
-- GRANT permissions (if using stockceram_user)
-- ============================================================
GRANT ALL ON TABLE customers       TO stockceram_user;
GRANT ALL ON TABLE credit_payments TO stockceram_user;
GRANT ALL ON SEQUENCE seq_customers       TO stockceram_user;
GRANT ALL ON SEQUENCE seq_credit_payments TO stockceram_user;
