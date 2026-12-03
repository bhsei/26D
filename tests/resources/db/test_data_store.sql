-- Test data of one small store: register R1, three products, two rentable items, one open session, one sale paid in cash
-- and one rental that is open. Used by the repository tests (W13). Same data, written for each database product.
INSERT INTO register (register_id) VALUES ('R1'), ('R2');
INSERT INTO customer (customer_id) VALUES ('R1-C0001');
INSERT INTO product (item_id, name, price_cents, stock_level, reorder_threshold, is_rentable, rental_fee_per_day_cents, deposit_cents, is_active) VALUES
    ('P-1001', 'Tent 2 persons',        8999, 4, 2, FALSE, NULL, NULL, TRUE),
    ('P-1002', 'Camping stove',         3450, 10, 3, FALSE, NULL, NULL, TRUE),
    ('P-2001', 'Kayak (rental)',       45000, 0, 0, TRUE, 2500, 10000, TRUE);
INSERT INTO item (serial_number, item_id, status, is_active) VALUES
    ('KY-0001', 'P-2001', 'RENTED', TRUE),
    ('KY-0002', 'P-2001', 'AVAILABLE', TRUE);
INSERT INTO cashier_session (session_id, register_id, employee_id, start_time, end_time, opening_cash_cents, closing_cash_cents, difference_cents, to_review, is_interrupted, reviewed_by, reviewed_at, review_reason) VALUES
    ('R1-S0001', 'R1', 'E-100', '2026-12-03T08:00:00Z', NULL, 20000, NULL, NULL, FALSE, FALSE, NULL, NULL, NULL);
INSERT INTO pos_transaction (transaction_id, type, session_id, customer_id, created_at, subtotal_cents, tax_cents, total_cents, is_complete, tax_to_correct, original_transaction_id, corrects_transaction_id) VALUES
    ('R1-T0001', 'SALE',   'R1-S0001', NULL,       '2026-12-03T08:15:00Z', 12449, 1027, 13476, TRUE, FALSE, NULL, NULL),
    ('R1-T0002', 'RENTAL', 'R1-S0001', 'R1-C0001', '2026-12-03T09:00:00Z',  7500,  619,  8119, TRUE, FALSE, NULL, NULL);
INSERT INTO sale_line (transaction_id, line_no, item_id, quantity, unit_price_cents, tax_cents, price_overridden_by) VALUES
    ('R1-T0001', 1, 'P-1001', 1, 8999, 742, NULL),
    ('R1-T0001', 2, 'P-1002', 1, 3450, 285, NULL);
INSERT INTO rental_line (transaction_id, line_no, serial_number, rental_period_days, rental_fee_cents, fee_tax_cents, due_date, deposit_cents) VALUES
    ('R1-T0002', 1, 'KY-0001', 3, 7500, 619, '2026-12-06', 10000);
INSERT INTO payment (payment_id, transaction_id, tender, amount_cents, paid_at, cash_tendered_cents, change_due_cents, card_last4, authorization_code, payment_service_transaction_id, payment_reference) VALUES
    ('R1-P0001', 'R1-T0001', 'CASH', 13476, '2026-12-03T08:15:30Z', 14000, 524, NULL, NULL, NULL, NULL);
INSERT INTO item_hold (serial_number, register_id, transaction_id, held_since) VALUES ('KY-0001', 'R1', 'R1-T0002', '2026-12-03T09:00:00Z');
