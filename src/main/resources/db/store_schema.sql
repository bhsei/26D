-- NewEra POS - store database shared by all registers (PostgreSQL, AD-05)
-- Generated from assets/data_model.puml (data model v1.1, W13); 17 tables: 'both' and 'store only' (data_model.md §4).
-- Money is whole cents (DR-17). Permissions of the register user: store_permissions.sql (data_model.md §4.6).

CREATE TABLE register (
    register_id TEXT NOT NULL,
    PRIMARY KEY (register_id)
);

CREATE TABLE customer (
    customer_id TEXT NOT NULL,
    PRIMARY KEY (customer_id)
);

CREATE TABLE settings (
    setting_key TEXT NOT NULL,
    setting_value TEXT NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (setting_key)
);

CREATE TABLE product (
    item_id TEXT NOT NULL,
    name TEXT NOT NULL,
    price_cents BIGINT NOT NULL CHECK (price_cents >= 0),
    stock_level INTEGER NOT NULL CHECK (stock_level >= 0),
    reorder_threshold INTEGER NOT NULL CHECK (reorder_threshold >= 0),
    is_rentable BOOLEAN NOT NULL,
    rental_fee_per_day_cents BIGINT CHECK (rental_fee_per_day_cents >= 0),
    deposit_cents BIGINT CHECK (deposit_cents >= 0),
    is_active BOOLEAN NOT NULL,
    PRIMARY KEY (item_id)
);

CREATE TABLE item (
    serial_number TEXT NOT NULL,
    item_id TEXT NOT NULL,
    status TEXT NOT NULL,
    is_active BOOLEAN NOT NULL,
    PRIMARY KEY (serial_number),
    FOREIGN KEY (item_id) REFERENCES product (item_id),
    CHECK (status IN ('AVAILABLE','RENTED','UNDER_MAINTENANCE'))
);

CREATE TABLE item_hold (
    serial_number TEXT NOT NULL,
    register_id TEXT NOT NULL,
    transaction_id TEXT NOT NULL,
    held_since TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (serial_number),
    FOREIGN KEY (serial_number) REFERENCES item (serial_number),
    FOREIGN KEY (register_id) REFERENCES register (register_id)
);

CREATE TABLE cashier_session (
    session_id TEXT NOT NULL,
    register_id TEXT NOT NULL,
    employee_id TEXT NOT NULL,
    start_time TIMESTAMPTZ NOT NULL,
    end_time TIMESTAMPTZ,
    opening_cash_cents BIGINT NOT NULL CHECK (opening_cash_cents >= 0),
    closing_cash_cents BIGINT CHECK (closing_cash_cents >= 0),
    difference_cents BIGINT,
    to_review BOOLEAN NOT NULL,
    is_interrupted BOOLEAN NOT NULL,
    reviewed_by TEXT,
    reviewed_at TIMESTAMPTZ,
    review_reason TEXT,
    PRIMARY KEY (session_id),
    FOREIGN KEY (register_id) REFERENCES register (register_id)
);

CREATE TABLE pos_transaction (
    transaction_id TEXT NOT NULL,
    type TEXT NOT NULL,
    session_id TEXT NOT NULL,
    customer_id TEXT,
    created_at TIMESTAMPTZ NOT NULL,
    subtotal_cents BIGINT NOT NULL CHECK (subtotal_cents >= 0),
    tax_cents BIGINT NOT NULL CHECK (tax_cents >= 0),
    total_cents BIGINT NOT NULL CHECK (total_cents >= 0),
    is_complete BOOLEAN NOT NULL,
    tax_to_correct BOOLEAN NOT NULL,
    original_transaction_id TEXT,
    corrects_transaction_id TEXT,
    PRIMARY KEY (transaction_id),
    FOREIGN KEY (session_id) REFERENCES cashier_session (session_id),
    FOREIGN KEY (customer_id) REFERENCES customer (customer_id),
    FOREIGN KEY (original_transaction_id) REFERENCES pos_transaction (transaction_id),
    FOREIGN KEY (corrects_transaction_id) REFERENCES pos_transaction (transaction_id),
    CHECK (type IN ('SALE','RETURN','RENTAL','RENTAL_RETURN'))
);

CREATE TABLE stock_difference (
    difference_id INTEGER GENERATED ALWAYS AS IDENTITY NOT NULL,
    item_id TEXT NOT NULL,
    register_id TEXT NOT NULL,
    transaction_id TEXT NOT NULL,
    missing_quantity INTEGER NOT NULL CHECK (missing_quantity >= 0),
    recorded_at TIMESTAMPTZ NOT NULL,
    is_checked BOOLEAN NOT NULL,
    PRIMARY KEY (difference_id),
    FOREIGN KEY (item_id) REFERENCES product (item_id),
    FOREIGN KEY (register_id) REFERENCES register (register_id),
    FOREIGN KEY (transaction_id) REFERENCES pos_transaction (transaction_id)
);

CREATE TABLE sale_line (
    transaction_id TEXT NOT NULL,
    line_no INTEGER NOT NULL,
    item_id TEXT NOT NULL,
    quantity INTEGER NOT NULL CHECK (quantity >= 0),
    unit_price_cents BIGINT NOT NULL CHECK (unit_price_cents >= 0),
    tax_cents BIGINT NOT NULL CHECK (tax_cents >= 0),
    price_overridden_by TEXT,
    PRIMARY KEY (transaction_id, line_no),
    FOREIGN KEY (transaction_id) REFERENCES pos_transaction (transaction_id),
    FOREIGN KEY (item_id) REFERENCES product (item_id)
);

CREATE TABLE return_line (
    transaction_id TEXT NOT NULL,
    line_no INTEGER NOT NULL,
    original_transaction_id TEXT NOT NULL,
    original_line_no INTEGER NOT NULL,
    quantity INTEGER NOT NULL CHECK (quantity >= 0),
    condition TEXT NOT NULL,
    price_paid_cents BIGINT NOT NULL CHECK (price_paid_cents >= 0),
    refund_cents BIGINT NOT NULL CHECK (refund_cents >= 0),
    refund_tax_cents BIGINT NOT NULL CHECK (refund_tax_cents >= 0),
    PRIMARY KEY (transaction_id, line_no),
    FOREIGN KEY (transaction_id) REFERENCES pos_transaction (transaction_id),
    FOREIGN KEY (original_transaction_id, original_line_no) REFERENCES sale_line (transaction_id, line_no)
);

CREATE TABLE rental_line (
    transaction_id TEXT NOT NULL,
    line_no INTEGER NOT NULL,
    serial_number TEXT NOT NULL,
    rental_period_days INTEGER NOT NULL,
    rental_fee_cents BIGINT NOT NULL CHECK (rental_fee_cents >= 0),
    fee_tax_cents BIGINT NOT NULL CHECK (fee_tax_cents >= 0),
    due_date DATE NOT NULL,
    deposit_cents BIGINT NOT NULL CHECK (deposit_cents >= 0),
    PRIMARY KEY (transaction_id, line_no),
    FOREIGN KEY (transaction_id) REFERENCES pos_transaction (transaction_id),
    FOREIGN KEY (serial_number) REFERENCES item (serial_number)
);

CREATE TABLE rental_return_line (
    transaction_id TEXT NOT NULL,
    line_no INTEGER NOT NULL,
    rental_transaction_id TEXT NOT NULL,
    rental_line_no INTEGER NOT NULL,
    returned_at TIMESTAMPTZ NOT NULL,
    condition TEXT NOT NULL,
    damage_note TEXT,
    days_late INTEGER NOT NULL CHECK (days_late >= 0),
    late_fee_cents BIGINT NOT NULL CHECK (late_fee_cents >= 0),
    late_fee_tax_cents BIGINT NOT NULL CHECK (late_fee_tax_cents >= 0),
    amount_kept_cents BIGINT NOT NULL CHECK (amount_kept_cents >= 0),
    amount_due_cents BIGINT NOT NULL CHECK (amount_due_cents >= 0),
    refund_total_cents BIGINT NOT NULL CHECK (refund_total_cents >= 0),
    confirmed_by TEXT,
    PRIMARY KEY (transaction_id, line_no),
    FOREIGN KEY (transaction_id) REFERENCES pos_transaction (transaction_id),
    FOREIGN KEY (rental_transaction_id, rental_line_no) REFERENCES rental_line (transaction_id, line_no),
    UNIQUE (rental_transaction_id, rental_line_no)
);

CREATE TABLE payment (
    payment_id TEXT NOT NULL,
    transaction_id TEXT NOT NULL,
    tender TEXT NOT NULL,
    amount_cents BIGINT NOT NULL CHECK (amount_cents >= 0),
    paid_at TIMESTAMPTZ NOT NULL,
    cash_tendered_cents BIGINT CHECK (cash_tendered_cents >= 0),
    change_due_cents BIGINT CHECK (change_due_cents >= 0),
    card_last4 TEXT,
    authorization_code TEXT,
    payment_service_transaction_id TEXT,
    payment_reference TEXT,
    PRIMARY KEY (payment_id),
    FOREIGN KEY (transaction_id) REFERENCES pos_transaction (transaction_id)
);

CREATE TABLE refund (
    refund_id TEXT NOT NULL,
    transaction_id TEXT NOT NULL,
    amount_cents BIGINT NOT NULL CHECK (amount_cents >= 0),
    tender TEXT NOT NULL,
    PRIMARY KEY (refund_id),
    FOREIGN KEY (transaction_id) REFERENCES pos_transaction (transaction_id)
);

CREATE TABLE refund_status (
    refund_id TEXT NOT NULL,
    status_no INTEGER NOT NULL,
    status TEXT NOT NULL,
    reference TEXT,
    changed_at TIMESTAMPTZ NOT NULL,
    approved_by TEXT,
    approval_reason TEXT,
    PRIMARY KEY (refund_id, status_no),
    FOREIGN KEY (refund_id) REFERENCES refund (refund_id),
    CHECK (status IN ('PENDING','CARD_REFUNDED','NEEDS_APPROVAL','CASH_PAID'))
);

CREATE TABLE sync_conflict (
    conflict_id TEXT NOT NULL,
    kind TEXT NOT NULL,
    serial_number TEXT NOT NULL,
    transaction_id TEXT NOT NULL,
    other_transaction_id TEXT NOT NULL,
    found_at TIMESTAMPTZ NOT NULL,
    is_resolved BOOLEAN NOT NULL,
    kept_transaction_id TEXT,
    resolved_by TEXT,
    resolved_at TIMESTAMPTZ,
    resolution_reason TEXT,
    PRIMARY KEY (conflict_id),
    FOREIGN KEY (serial_number) REFERENCES item (serial_number),
    FOREIGN KEY (transaction_id) REFERENCES pos_transaction (transaction_id),
    FOREIGN KEY (other_transaction_id) REFERENCES pos_transaction (transaction_id),
    FOREIGN KEY (kept_transaction_id) REFERENCES pos_transaction (transaction_id)
);

-- The settings with a value in the data model (data_model.md §4.1, review #70 E-6, FR-76). The other keys (default tax rate, currency code,
-- reorder threshold, timeouts) are written at installation or by the test data; the catalog import writes catalog_file_name and catalog_file_date.
INSERT INTO settings (setting_key, setting_value, updated_at) VALUES
    ('employee_list_max_age_hours', '24', now()),
    ('accounting_warning_hours', '1', now());
