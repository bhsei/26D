-- Demo data of NewEra POS (W14): products, rentable items, one customer and one rental that is 2 days late, so every
-- use case can be shown in the browser. Loaded by PosApplication with -Dpos.demo=true when the local database has no
-- product yet. The employees come from the HR System stub: cashier E-100 (PIN 1234), store manager E-200 (PIN 9999).
-- The dates are relative to today, so the rental is always late on the day of the demo.
INSERT INTO settings (setting_key, setting_value, updated_at) VALUES
    ('default_tax_rate', '0.0825', strftime('%Y-%m-%dT%H:%M:%SZ', 'now'));
INSERT INTO customer (customer_id) VALUES ('R01-C000001'), ('R01-C000002');
INSERT INTO product (item_id, name, price_cents, stock_level, reorder_threshold, is_rentable, rental_fee_per_day_cents, deposit_cents, is_active) VALUES
    ('P-1001', 'Tent 2 persons',          8999,  6, 2, 0, NULL, NULL, 1),
    ('P-1002', 'Camping stove',           3450, 10, 3, 0, NULL, NULL, 1),
    ('P-1003', 'Sleeping bag',            5990,  8, 2, 0, NULL, NULL, 1),
    ('P-1004', 'Headlamp',                1999, 25, 5, 0, NULL, NULL, 1),
    ('P-1005', 'Water bottle 1 l',         899, 40, 10, 0, NULL, NULL, 1),
    ('P-1006', 'Hiking boots',           11900,  1, 2, 0, NULL, NULL, 1),
    ('P-2001', 'Kayak (rental)',         45000,  0, 0, 1, 2500, 10000, 1),
    ('P-2002', 'Mountain bike (rental)', 69000,  0, 0, 1, 1800,  8000, 1);
INSERT INTO item (serial_number, item_id, status, is_active) VALUES
    ('KY-0001', 'P-2001', 'RENTED', 1),
    ('KY-0002', 'P-2001', 'AVAILABLE', 1),
    ('BK-0001', 'P-2002', 'AVAILABLE', 1),
    ('BK-0002', 'P-2002', 'AVAILABLE', 1);
INSERT INTO cashier_session (session_id, register_id, employee_id, start_time, end_time, opening_cash_cents, closing_cash_cents, difference_cents, to_review, is_interrupted, reviewed_by, reviewed_at, review_reason) VALUES
    ('R01-S0001', 'R01', 'E-100', strftime('%Y-%m-%dT09:00:00Z', 'now', '-5 days'), strftime('%Y-%m-%dT18:00:00Z', 'now', '-5 days'),
     20000, 38119, 0, 0, 0, NULL, NULL, NULL);
INSERT INTO pos_transaction (transaction_id, type, session_id, customer_id, created_at, subtotal_cents, tax_cents, total_cents, is_complete, tax_to_correct, original_transaction_id, corrects_transaction_id) VALUES
    ('R01-000001', 'RENTAL', 'R01-S0001', 'R01-C000001', strftime('%Y-%m-%dT10:00:00Z', 'now', '-5 days'), 7500, 619, 18119, 1, 0, NULL, NULL);
INSERT INTO rental_line (transaction_id, line_no, serial_number, rental_period_days, rental_fee_cents, fee_tax_cents, due_date, deposit_cents) VALUES
    ('R01-000001', 1, 'KY-0001', 3, 7500, 619, date('now', '-2 days'), 10000);
INSERT INTO payment (payment_id, transaction_id, tender, amount_cents, paid_at, cash_tendered_cents, change_due_cents, card_last4, authorization_code, payment_service_transaction_id, payment_reference) VALUES
    ('R01-000001-P', 'R01-000001', 'CASH', 18119, strftime('%Y-%m-%dT10:00:20Z', 'now', '-5 days'), 20000, 1881, NULL, NULL, NULL, NULL);
INSERT INTO local_hold (serial_number, transaction_id, held_since) VALUES ('KY-0001', 'R01-000001', strftime('%Y-%m-%dT10:00:00Z', 'now', '-5 days'));
UPDATE register_state SET transaction_counter = 1, customer_counter = 2, last_transaction_id = 'R01-000001' WHERE register_id = 'R01';
