# Database scripts

SQL scripts of the two databases of NewEra POS (AD-05). They are generated from the data model v1.1 ([`docs/design/data_model.md`](../../../../docs/design/data_model.md), [`assets/data_model.puml`](../../../../assets/data_model.puml)): the tables, columns, keys and relations are the ones of the data model. If the data model changes, these scripts change in the same week.

| File | Database | Content |
| --- | --- | --- |
| `local_schema.sql` | Local database of one register (SQLite) | 21 tables: the ones shared with the store database and the local ones (queue, holds, sync list, employee copy, register state) |
| `store_schema.sql` | Store database (PostgreSQL) | 17 tables: the shared ones and the store ones (`item_hold`, `stock_difference`, `sync_conflict`) |
| `store_permissions.sql` | Store database (PostgreSQL) | The rights of the user `pos_register` (data model §4.6): insert only for completed transactions, the few allowed updates, no delete |

Test data (one register, three products, one open session, one sale and one open rental): `tests/resources/db/test_data_local.sql` and `test_data_store.sql`.

## Try the local database (SQLite)

```
sqlite3 test.db
PRAGMA foreign_keys = ON;
.read src/main/resources/db/local_schema.sql
.read tests/resources/db/test_data_local.sql
.tables
```
The connection of the program must also run `PRAGMA foreign_keys = ON` (SQLite does not check the foreign keys by default).

## Try the store database (PostgreSQL)

```
createdb store
psql -d store -f src/main/resources/db/store_schema.sql
psql -d store -f src/main/resources/db/store_permissions.sql
psql -d store -f tests/resources/db/test_data_store.sql
```

## Tests of `JdbcStoreDatabaseSync` (PostgreSQL)

The 40 tests of `JdbcStoreDatabaseSyncTest` run against a real PostgreSQL server. Without one they are skipped, so `mvn test` works anyway. To run them, make an empty database whose name has "test" in it (the tests drop and create its tables) and set the owner of the database in the environment:

```
createdb pos_test
set POS_TEST_PG_URL=jdbc:postgresql://localhost:5432/pos_test
set POS_TEST_PG_USER=postgres
set POS_TEST_PG_PASSWORD=your-password
mvn test
```
On Linux or macOS use `export` instead of `set`. The tests load `store_schema.sql`, `store_permissions.sql` and `test_data_store.sql` and then connect as `pos_register` (password in `POS_TEST_PG_REGISTER_PASSWORD`, none by default), so they also check that the rights of the register are enough for what the class does.

## Conventions

- Money is a whole number of cents (`..._cents`, DR-17); a column of money or of a quantity is never negative, except `difference_cents`.
- A boolean is `INTEGER` 0/1 in SQLite and `BOOLEAN` in PostgreSQL. A timestamp is ISO-8601 UTC text in SQLite (`2026-12-03T08:15:00Z`) and `TIMESTAMPTZ` in PostgreSQL.
- The values of `item.status`, `pos_transaction.type`, `refund_status.status`, `accounting_queue.status` and `store_sync_list.kind` are checked by the database. The other value lists (tender, condition) are decided by the domain classes.
- `employee_id`, `reviewed_by`, `approved_by`, `confirmed_by` and `price_overridden_by` are employee IDs of the HR System and have no foreign key (DR-11).
