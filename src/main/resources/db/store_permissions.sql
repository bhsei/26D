-- NewEra POS - what the database user of the register may do in the store database (data_model.md §4.6, AD-05, DR-04)
-- Run once as the owner of the store database, after store_schema.sql. The user is created by the installer; the password is not in the repository.
DO $$ BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'pos_register') THEN
        CREATE ROLE pos_register LOGIN;
    END IF;
END $$;

REVOKE ALL ON ALL TABLES IN SCHEMA public FROM pos_register;
GRANT USAGE ON SCHEMA public TO pos_register;

-- Insert only (no update, no delete): completed transactions and their parts, customers
GRANT SELECT, INSERT ON pos_transaction, sale_line, return_line, rental_line, rental_return_line, payment, refund, refund_status, customer TO pos_register;

-- stock_difference: insert, and update of is_checked only (FR-68)
GRANT SELECT, INSERT ON stock_difference TO pos_register;
GRANT UPDATE (is_checked) ON stock_difference TO pos_register;

-- sync_conflict: insert, and the five columns of the resolution only
GRANT SELECT, INSERT ON sync_conflict TO pos_register;
GRANT UPDATE (is_resolved, kept_transaction_id, resolved_by, resolved_at, resolution_reason) ON sync_conflict TO pos_register;

-- cashier_session: insert, and update when it closes and when it is reviewed; no delete
GRANT SELECT, INSERT ON cashier_session TO pos_register;
GRANT UPDATE (end_time, closing_cash_cents, difference_cents, to_review, is_interrupted, reviewed_by, reviewed_at, review_reason) ON cashier_session TO pos_register;

-- item_hold: insert and delete
GRANT SELECT, INSERT, DELETE ON item_hold TO pos_register;

-- item: update of status only (rental, rental return); the catalog import also inserts items
GRANT SELECT, INSERT ON item TO pos_register;
GRANT UPDATE (status, is_active) ON item TO pos_register;

-- product: update of stock_level (by quantity); insert and update for the catalog import (IR-17); no delete
GRANT SELECT, INSERT, UPDATE ON product TO pos_register;

-- settings: update (store manager request, BR-04; catalog file keys at the import, IR-17)
GRANT SELECT, INSERT, UPDATE ON settings TO pos_register;

-- register: read only
GRANT SELECT ON register TO pos_register;
