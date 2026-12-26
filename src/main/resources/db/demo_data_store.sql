-- Demo data of the store database, to run the demo (-Dpos.demo=true) with PostgreSQL. Run once as the owner of the
-- database, after store_schema.sql and store_permissions.sql, on the same day as the first start of the demo.
-- It has the same products, items, customers, session and rental as demo_data.sql of the register: without the rental
-- R01-000001 the store database refuses its rental return, and every later record of the register waits behind it.
INSERT INTO register (register_id) VALUES ('R01');
INSERT INTO settings (setting_key, setting_value, updated_at) VALUES ('default_tax_rate', '0.0825', now())
    ON CONFLICT (setting_key) DO NOTHING;
INSERT INTO customer (customer_id) VALUES ('R01-C000001'), ('R01-C000002');
INSERT INTO product (item_id, name, price_cents, stock_level, reorder_threshold, is_rentable, rental_fee_per_day_cents, deposit_cents, is_active) VALUES
    ('P-1001', 'Tent 2 persons',          8999,  6, 2, FALSE, NULL, NULL, TRUE),
    ('P-1002', 'Camping stove',           3450, 10, 3, FALSE, NULL, NULL, TRUE),
    ('P-1003', 'Sleeping bag',            5990,  8, 2, FALSE, NULL, NULL, TRUE),
    ('P-1004', 'Headlamp',                1999, 25, 5, FALSE, NULL, NULL, TRUE),
    ('P-1005', 'Water bottle 1 l',         899, 40, 10, FALSE, NULL, NULL, TRUE),
    ('P-1006', 'Hiking boots',           11900,  1, 2, FALSE, NULL, NULL, TRUE),
    ('P-2001', 'Kayak (rental)',         45000,  0, 0, TRUE, 2500, 10000, TRUE),
    ('P-2002', 'Mountain bike (rental)', 69000,  0, 0, TRUE, 1800,  8000, TRUE);
INSERT INTO item (serial_number, item_id, status, is_active) VALUES
    ('KY-0001', 'P-2001', 'RENTED', TRUE), ('KY-0002', 'P-2001', 'AVAILABLE', TRUE),
    ('BK-0001', 'P-2002', 'AVAILABLE', TRUE), ('BK-0002', 'P-2002', 'AVAILABLE', TRUE);
INSERT INTO cashier_session (session_id, register_id, employee_id, start_time, end_time, opening_cash_cents, closing_cash_cents,
                             difference_cents, to_review, is_interrupted) VALUES
    ('R01-S0001', 'R01', 'E-100', now() - INTERVAL '5 days', now() - INTERVAL '4 days 15 hours', 20000, 38119, 0, FALSE, FALSE);
INSERT INTO pos_transaction (transaction_id, type, session_id, customer_id, created_at, subtotal_cents, tax_cents, total_cents, is_complete, tax_to_correct) VALUES
    ('R01-000001', 'RENTAL', 'R01-S0001', 'R01-C000001', now() - INTERVAL '5 days', 7500, 619, 18119, TRUE, FALSE);
INSERT INTO rental_line (transaction_id, line_no, serial_number, rental_period_days, rental_fee_cents, fee_tax_cents, due_date, deposit_cents) VALUES
    ('R01-000001', 1, 'KY-0001', 3, 7500, 619, CURRENT_DATE - 2, 10000);
INSERT INTO payment (payment_id, transaction_id, tender, amount_cents, paid_at, cash_tendered_cents, change_due_cents) VALUES
    ('R01-000001-P', 'R01-000001', 'CASH', 18119, now() - INTERVAL '5 days', 20000, 1881);
