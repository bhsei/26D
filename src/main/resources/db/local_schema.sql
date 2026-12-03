-- NewEra POS - local database of one register (SQLite, AD-05)
-- Generated from assets/data_model.puml (data model v1.1, W13); 21 tables: 'both' and 'local only' (data_model.md §4).
-- Booleans are INTEGER 0/1, timestamps are ISO-8601 UTC text, money is whole cents (DR-17).
-- The connection must run: PRAGMA foreign_keys = ON;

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
    updated_at TEXT NOT NULL,
    PRIMARY KEY (setting_key)
);

CREATE TABLE product (
    item_id TEXT NOT NULL,
    name TEXT NOT NULL,
    price_cents INTEGER NOT NULL CHECK (price_cents >= 0),
    stock_level INTEGER NOT NULL CHECK (stock_level >= 0),
    reorder_threshold INTEGER NOT NULL CHECK (reorder_threshold >= 0),
    is_rentable INTEGER NOT NULL CHECK (is_rentable IN (0,1)),
    rental_fee_per_day_cents INTEGER CHECK (rental_fee_per_day_cents >= 0),
    deposit_cents INTEGER CHECK (deposit_cents >= 0),
    is_active INTEGER NOT NULL CHECK (is_active IN (0,1)),
    PRIMARY KEY (item_id)
);

CREATE TABLE item (
    serial_number TEXT NOT NULL,
    item_id TEXT NOT NULL,
    status TEXT NOT NULL,
    is_active INTEGER NOT NULL CHECK (is_active IN (0,1)),
    PRIMARY KEY (serial_number),
    FOREIGN KEY (item_id) REFERENCES product (item_id),
    CHECK (status IN ('AVAILABLE','RENTED','UNDER_MAINTENANCE'))
);

CREATE TABLE cashier_session (
    session_id TEXT NOT NULL,
    register_id TEXT NOT NULL,
    employee_id TEXT NOT NULL,
    start_time TEXT NOT NULL,
    end_time TEXT,
    opening_cash_cents INTEGER NOT NULL CHECK (opening_cash_cents >= 0),
    closing_cash_cents INTEGER CHECK (closing_cash_cents >= 0),
    difference_cents INTEGER,
    to_review INTEGER NOT NULL CHECK (to_review IN (0,1)),
    is_interrupted INTEGER NOT NULL CHECK (is_interrupted IN (0,1)),
    reviewed_by TEXT,
    reviewed_at TEXT,
    review_reason TEXT,
    PRIMARY KEY (session_id),
    FOREIGN KEY (register_id) REFERENCES register (register_id)
);

CREATE TABLE pos_transaction (
    transaction_id TEXT NOT NULL,
    type TEXT NOT NULL,
    session_id TEXT NOT NULL,
    customer_id TEXT,
    created_at TEXT NOT NULL,
    subtotal_cents INTEGER NOT NULL CHECK (subtotal_cents >= 0),
    tax_cents INTEGER NOT NULL CHECK (tax_cents >= 0),
    total_cents INTEGER NOT NULL CHECK (total_cents >= 0),
    is_complete INTEGER NOT NULL CHECK (is_complete IN (0,1)),
    tax_to_correct INTEGER NOT NULL CHECK (tax_to_correct IN (0,1)),
    original_transaction_id TEXT,
    corrects_transaction_id TEXT,
    PRIMARY KEY (transaction_id),
    FOREIGN KEY (session_id) REFERENCES cashier_session (session_id),
    FOREIGN KEY (customer_id) REFERENCES customer (customer_id),
    FOREIGN KEY (original_transaction_id) REFERENCES pos_transaction (transaction_id),
    FOREIGN KEY (corrects_transaction_id) REFERENCES pos_transaction (transaction_id),
    CHECK (type IN ('SALE','RETURN','RENTAL','RENTAL_RETURN'))
);

CREATE TABLE sale_line (
    transaction_id TEXT NOT NULL,
    line_no INTEGER NOT NULL,
    item_id TEXT NOT NULL,
    quantity INTEGER NOT NULL CHECK (quantity >= 0),
    unit_price_cents INTEGER NOT NULL CHECK (unit_price_cents >= 0),
    tax_cents INTEGER NOT NULL CHECK (tax_cents >= 0),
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
    price_paid_cents INTEGER NOT NULL CHECK (price_paid_cents >= 0),
    refund_cents INTEGER NOT NULL CHECK (refund_cents >= 0),
    refund_tax_cents INTEGER NOT NULL CHECK (refund_tax_cents >= 0),
    PRIMARY KEY (transaction_id, line_no),
    FOREIGN KEY (transaction_id) REFERENCES pos_transaction (transaction_id),
    FOREIGN KEY (original_transaction_id, original_line_no) REFERENCES sale_line (transaction_id, line_no)
);

CREATE TABLE rental_line (
    transaction_id TEXT NOT NULL,
    line_no INTEGER NOT NULL,
    serial_number TEXT NOT NULL,
    rental_period_days INTEGER NOT NULL,
    rental_fee_cents INTEGER NOT NULL CHECK (rental_fee_cents >= 0),
    fee_tax_cents INTEGER NOT NULL CHECK (fee_tax_cents >= 0),
    due_date TEXT NOT NULL,
    deposit_cents INTEGER NOT NULL CHECK (deposit_cents >= 0),
    PRIMARY KEY (transaction_id, line_no),
    FOREIGN KEY (transaction_id) REFERENCES pos_transaction (transaction_id),
    FOREIGN KEY (serial_number) REFERENCES item (serial_number)
);

CREATE TABLE rental_return_line (
    transaction_id TEXT NOT NULL,
    line_no INTEGER NOT NULL,
    rental_transaction_id TEXT NOT NULL,
    rental_line_no INTEGER NOT NULL,
    returned_at TEXT NOT NULL,
    condition TEXT NOT NULL,
    damage_note TEXT,
    days_late INTEGER NOT NULL CHECK (days_late >= 0),
    late_fee_cents INTEGER NOT NULL CHECK (late_fee_cents >= 0),
    late_fee_tax_cents INTEGER NOT NULL CHECK (late_fee_tax_cents >= 0),
    amount_kept_cents INTEGER NOT NULL CHECK (amount_kept_cents >= 0),
    amount_due_cents INTEGER NOT NULL CHECK (amount_due_cents >= 0),
    refund_total_cents INTEGER NOT NULL CHECK (refund_total_cents >= 0),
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
    amount_cents INTEGER NOT NULL CHECK (amount_cents >= 0),
    paid_at TEXT NOT NULL,
    cash_tendered_cents INTEGER CHECK (cash_tendered_cents >= 0),
    change_due_cents INTEGER CHECK (change_due_cents >= 0),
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
    amount_cents INTEGER NOT NULL CHECK (amount_cents >= 0),
    tender TEXT NOT NULL,
    PRIMARY KEY (refund_id),
    FOREIGN KEY (transaction_id) REFERENCES pos_transaction (transaction_id)
);

CREATE TABLE refund_status (
    refund_id TEXT NOT NULL,
    status_no INTEGER NOT NULL,
    status TEXT NOT NULL,
    reference TEXT,
    changed_at TEXT NOT NULL,
    approved_by TEXT,
    approval_reason TEXT,
    PRIMARY KEY (refund_id, status_no),
    FOREIGN KEY (refund_id) REFERENCES refund (refund_id),
    CHECK (status IN ('PENDING','CARD_REFUNDED','NEEDS_APPROVAL','CASH_PAID'))
);

CREATE TABLE accounting_queue (
    seq INTEGER PRIMARY KEY AUTOINCREMENT,
    transaction_id TEXT NOT NULL UNIQUE,
    payload TEXT NOT NULL,
    queued_at TEXT NOT NULL,
    attempts INTEGER NOT NULL CHECK (attempts >= 0),
    last_attempt_at TEXT,
    status TEXT NOT NULL,
    rejected_reason TEXT,
    FOREIGN KEY (transaction_id) REFERENCES pos_transaction (transaction_id),
    CHECK (status IN ('WAITING','REJECTED'))
);

CREATE TABLE accounting_correction (
    correction_id INTEGER PRIMARY KEY AUTOINCREMENT,
    transaction_id TEXT NOT NULL,
    old_payload TEXT NOT NULL,
    rejected_reason TEXT NOT NULL,
    corrected_by TEXT NOT NULL,
    reason TEXT NOT NULL,
    corrected_at TEXT NOT NULL,
    FOREIGN KEY (transaction_id) REFERENCES pos_transaction (transaction_id)
);

CREATE TABLE local_hold (
    serial_number TEXT NOT NULL,
    transaction_id TEXT NOT NULL,
    held_since TEXT NOT NULL,
    PRIMARY KEY (serial_number),
    FOREIGN KEY (serial_number) REFERENCES item (serial_number)
);

CREATE TABLE store_sync_list (
    seq INTEGER PRIMARY KEY AUTOINCREMENT,
    kind TEXT NOT NULL,
    record_id TEXT NOT NULL,
    queued_at TEXT NOT NULL,
    sent_at TEXT,
    CHECK (kind IN ('TRANSACTION','SESSION','REFUND_STATUS','HOLD_RELEASE'))
);

CREATE TABLE open_authorization (
    transaction_id TEXT NOT NULL,
    payment_reference TEXT NOT NULL,
    created_at TEXT NOT NULL,
    PRIMARY KEY (transaction_id)
);

CREATE TABLE employee_copy (
    employee_id TEXT NOT NULL,
    name TEXT NOT NULL,
    role TEXT NOT NULL,
    is_active INTEGER NOT NULL CHECK (is_active IN (0,1)),
    pin_hash TEXT NOT NULL,
    pin_salt TEXT NOT NULL,
    updated_at TEXT NOT NULL,
    PRIMARY KEY (employee_id)
);

CREATE TABLE register_state (
    register_id TEXT NOT NULL,
    transaction_counter INTEGER NOT NULL CHECK (transaction_counter >= 0),
    customer_counter INTEGER NOT NULL CHECK (customer_counter >= 0),
    last_transaction_id TEXT,
    last_synced_at TEXT,
    employee_list_updated_at TEXT,
    PRIMARY KEY (register_id),
    FOREIGN KEY (register_id) REFERENCES register (register_id),
    FOREIGN KEY (last_transaction_id) REFERENCES pos_transaction (transaction_id)
);

-- The only setting with a value in the data model (data_model.md §4.1, review #70 E-6). The other keys (default tax rate, currency code,
-- reorder threshold, timeouts) are written at installation or by the test data; the catalog import writes catalog_file_name and catalog_file_date.
INSERT INTO settings (setting_key, setting_value, updated_at) VALUES
    ('employee_list_max_age_hours', '24', strftime('%Y-%m-%dT%H:%M:%SZ','now'));
