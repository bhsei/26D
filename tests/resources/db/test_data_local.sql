-- Test data of one small store: register R01, three products, two rentable items, one open session, one sale paid in cash
-- and one rental that is open, and the default tax rate of the settings (IR-05). Used by the repository tests (W13). Same data, written for each database product.
INSERT INTO register (register_id) VALUES ('R01'), ('R02');
INSERT INTO customer (customer_id) VALUES ('R01-C000001');
INSERT INTO product (item_id, name, price_cents, stock_level, reorder_threshold, is_rentable, rental_fee_per_day_cents, deposit_cents, is_active) VALUES
    ('P-1001', 'Tent 2 persons',        8999, 4, 2, 0, NULL, NULL, 1),
    ('P-1002', 'Camping stove',         3450, 10, 3, 0, NULL, NULL, 1),
    ('P-2001', 'Kayak (rental)',       45000, 0, 0, 1, 2500, 10000, 1);
INSERT INTO item (serial_number, item_id, status, is_active) VALUES
    ('KY-0001', 'P-2001', 'RENTED', 1),
    ('KY-0002', 'P-2001', 'AVAILABLE', 1);
INSERT INTO cashier_session (session_id, register_id, employee_id, start_time, end_time, opening_cash_cents, closing_cash_cents, difference_cents, to_review, is_interrupted, reviewed_by, reviewed_at, review_reason) VALUES
    ('R01-S0001', 'R01', 'E-100', '2026-12-03T08:00:00Z', NULL, 20000, NULL, NULL, 0, 0, NULL, NULL, NULL);
INSERT INTO pos_transaction (transaction_id, type, session_id, customer_id, created_at, subtotal_cents, tax_cents, total_cents, is_complete, tax_to_correct, original_transaction_id, corrects_transaction_id) VALUES
    ('R01-000001', 'SALE',   'R01-S0001', NULL,       '2026-12-03T08:15:00Z', 12449, 1027, 13476, 1, 0, NULL, NULL),
    ('R01-000002', 'RENTAL', 'R01-S0001', 'R01-C000001', '2026-12-03T09:00:00Z',  7500,  619, 18119, 1, 0, NULL, NULL);
INSERT INTO sale_line (transaction_id, line_no, item_id, quantity, unit_price_cents, tax_cents, price_overridden_by) VALUES
    ('R01-000001', 1, 'P-1001', 1, 8999, 742, NULL),
    ('R01-000001', 2, 'P-1002', 1, 3450, 285, NULL);
INSERT INTO rental_line (transaction_id, line_no, serial_number, rental_period_days, rental_fee_cents, fee_tax_cents, due_date, deposit_cents) VALUES
    ('R01-000002', 1, 'KY-0001', 3, 7500, 619, '2026-12-06', 10000);
INSERT INTO payment (payment_id, transaction_id, tender, amount_cents, paid_at, cash_tendered_cents, change_due_cents, card_last4, authorization_code, payment_service_transaction_id, payment_reference) VALUES
    ('R01-000001-P', 'R01-000001', 'CASH', 13476, '2026-12-03T08:15:30Z', 14000, 524, NULL, NULL, NULL, NULL),
    ('R01-000002-P', 'R01-000002', 'CASH', 18119, '2026-12-03T09:00:20Z', 20000, 1881, NULL, NULL, NULL, NULL);
INSERT INTO employee_copy (employee_id, name, role, is_active, pin_hash, pin_salt, updated_at) VALUES
    ('E-100', 'Test Cashier', 'CASHIER', 1, 'not-a-real-hash', 'not-a-real-salt', '2026-12-03T07:00:00Z'),
    ('E-200', 'Test Manager', 'STORE_MANAGER', 1, 'not-a-real-hash', 'not-a-real-salt', '2026-12-03T07:00:00Z');
INSERT INTO register_state (register_id, transaction_counter, customer_counter, last_transaction_id, last_synced_at, employee_list_updated_at) VALUES
    ('R01', 2, 1, 'R01-000002', '2026-12-03T08:00:00Z', '2026-12-03T07:00:00Z');
INSERT INTO settings (setting_key, setting_value, updated_at) VALUES ('default_tax_rate', '0.0825', '2026-12-03T07:00:00Z');
INSERT INTO local_hold (serial_number, transaction_id, held_since) VALUES ('KY-0001', 'R01-000002', '2026-12-03T09:00:00Z');
INSERT INTO accounting_queue (transaction_id, payload, queued_at, attempts, last_attempt_at, status, rejected_reason) VALUES
    ('R01-000001', '{"transactionID":"R01-000001","type":"SALE","dateTime":"2026-12-03T08:15:00Z","subtotalCents":12449,"taxCents":1027,"totalCents":13476,"taxToBeCorrected":false,"tender":"CASH","authorizationCode":null}', '2026-12-03T08:15:31Z', 0, NULL, 'WAITING', NULL),
    ('R01-000002', '{"transactionID":"R01-000002","type":"RENTAL","dateTime":"2026-12-03T09:00:00Z","subtotalCents":7500,"taxCents":619,"totalCents":18119,"taxToBeCorrected":false,"tender":"CASH","authorizationCode":null}', '2026-12-03T09:00:31Z', 0, NULL, 'WAITING', NULL);
INSERT INTO store_sync_list (kind, record_id, queued_at, sent_at) VALUES
    ('SESSION', 'R01-S0001', '2026-12-03T08:00:01Z', '2026-12-03T08:00:02Z'),
    ('TRANSACTION', 'R01-000001', '2026-12-03T08:15:31Z', NULL),
    ('TRANSACTION', 'R01-000002', '2026-12-03T09:00:31Z', NULL);
