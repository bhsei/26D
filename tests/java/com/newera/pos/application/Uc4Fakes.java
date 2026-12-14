package com.newera.pos.application;

import com.newera.pos.application.interfaces.CashDrawer;
import com.newera.pos.application.interfaces.DrawerReason;
import com.newera.pos.application.interfaces.DrawerStatus;
import com.newera.pos.application.interfaces.EmployeeCheck;
import com.newera.pos.application.interfaces.EmployeeEntry;
import com.newera.pos.application.interfaces.EmployeeList;
import com.newera.pos.application.interfaces.EmployeeListResult;
import com.newera.pos.application.interfaces.HRSystem;
import com.newera.pos.application.interfaces.SessionRepository;
import com.newera.pos.application.interfaces.Settings;
import com.newera.pos.application.interfaces.SettingsRepository;
import com.newera.pos.application.interfaces.StorageException;
import com.newera.pos.domain.catalog.ProductCatalog;
import com.newera.pos.domain.store.CashierSession;
import com.newera.pos.domain.store.EmployeeRole;
import com.newera.pos.technical.external.stub.HRSystemStub;
import com.newera.pos.technical.logging.EventLog;
import java.lang.reflect.Proxy;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/**
 * Fakes for the tests of UC4 (DC-01: no real database and no real external system). The small interfaces have a
 * hand-written fake that is easy to read; the large ones (TransactionRepository, StoreDatabaseSync, ...) use
 * {@link #fake}, which answers only the methods that a test names and fails on any other call.
 */
final class Uc4Fakes {

    private Uc4Fakes() {
    }

    /** A fake of an interface: the answers by method name; any other method is a test error. */
    @SuppressWarnings("unchecked")
    static <T> T fake(Class<T> type, Map<String, Function<Object[], Object>> answers) {
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, (proxy, method, args) -> {
            Function<Object[], Object> answer = answers.get(method.getName());
            if (answer == null) {
                throw new UnsupportedOperationException("not expected in this test: " + method.getName());
            }
            return answer.apply(args);
        });
    }

    /** The answers of a fake, by method name. Overloads for 0 to 4 methods keep the call sites short. */
    static Map<String, Function<Object[], Object>> answers() {
        return new HashMap<>();
    }

    static Map<String, Function<Object[], Object>> answers(String n1, Function<Object[], Object> f1) {
        Map<String, Function<Object[], Object>> map = answers();
        map.put(n1, f1);
        return map;
    }

    static Map<String, Function<Object[], Object>> answers(String n1, Function<Object[], Object> f1,
                                                           String n2, Function<Object[], Object> f2) {
        Map<String, Function<Object[], Object>> map = answers(n1, f1);
        map.put(n2, f2);
        return map;
    }

    static Map<String, Function<Object[], Object>> answers(String n1, Function<Object[], Object> f1,
                                                           String n2, Function<Object[], Object> f2,
                                                           String n3, Function<Object[], Object> f3) {
        Map<String, Function<Object[], Object>> map = answers(n1, f1, n2, f2);
        map.put(n3, f3);
        return map;
    }

    static Map<String, Function<Object[], Object>> answers(String n1, Function<Object[], Object> f1,
                                                           String n2, Function<Object[], Object> f2,
                                                           String n3, Function<Object[], Object> f3,
                                                           String n4, Function<Object[], Object> f4) {
        Map<String, Function<Object[], Object>> map = answers(n1, f1, n2, f2, n3, f3);
        map.put(n4, f4);
        return map;
    }

    static Map<String, Function<Object[], Object>> answers(String n1, Function<Object[], Object> f1,
                                                           String n2, Function<Object[], Object> f2,
                                                           String n3, Function<Object[], Object> f3,
                                                           String n4, Function<Object[], Object> f4,
                                                           String n5, Function<Object[], Object> f5,
                                                           String n6, Function<Object[], Object> f6) {
        Map<String, Function<Object[], Object>> map = answers(n1, f1, n2, f2, n3, f3, n4, f4);
        map.put(n5, f5);
        map.put(n6, f6);
        return map;
    }

    /** The salted hash entry of an employee of the local list, in the format of the HR System. */
    static EmployeeEntry entry(String id, String name, EmployeeRole role, boolean active, String pin) {
        String salt = "c2FsdC1mb3ItdGVzdHM=";
        return new EmployeeEntry(id, name, role, active, HRSystemStub.hash(pin, salt), salt);
    }

    /** HR System fake: knows a few employees and can be switched to "not available". */
    static class FakeHR implements HRSystem {
        private final Map<String, EmployeeEntry> list = new HashMap<>();
        private final Map<String, String> pins = new HashMap<>();
        boolean available = true;
        EmployeeListResult listAnswer;
        int checks;

        FakeHR() {
            add("E-100", "Test Cashier", EmployeeRole.CASHIER, true, "1234");
            add("E-200", "Test Manager", EmployeeRole.STORE_MANAGER, true, "9999");
            add("E-300", "Former Cashier", EmployeeRole.CASHIER, false, "1111");
        }

        void add(String id, String name, EmployeeRole role, boolean active, String pin) {
            list.put(id, entry(id, name, role, active, pin));
            pins.put(id, pin);
        }

        @Override
        public EmployeeCheck checkEmployee(String employeeID, String pin) {
            checks++;
            if (!available) {
                return EmployeeCheck.notAvailable(employeeID);
            }
            EmployeeEntry e = list.get(employeeID);
            if (e == null || !e.active() || !pins.get(employeeID).equals(pin)) {
                return EmployeeCheck.invalid(employeeID);
            }
            return EmployeeCheck.valid(employeeID, e.name(), e.role());
        }

        @Override
        public EmployeeListResult employeeList() {
            if (listAnswer != null) {
                return listAnswer;
            }
            return available ? EmployeeListResult.ok(new ArrayList<>(list.values())) : EmployeeListResult.notAvailable();
        }
    }

    /** Local employee list fake. */
    static class FakeEmployeeList implements EmployeeList {
        final Map<String, EmployeeEntry> entries = new HashMap<>();
        Instant lastUpdate;
        List<EmployeeEntry> replacedWith;

        @Override
        public Optional<EmployeeEntry> find(String employeeID) {
            return Optional.ofNullable(entries.get(employeeID));
        }

        @Override
        public Optional<Instant> lastUpdate() {
            return Optional.ofNullable(lastUpdate);
        }

        @Override
        public void replaceAll(List<EmployeeEntry> fromHRSystem) {
            replacedWith = fromHRSystem;
        }

        @Override
        public void setLocallyDisabled(String employeeID, boolean disabled, String managerID) {
            throw new UnsupportedOperationException("not used by UC4");
        }
    }

    /** Local session repository fake: remembers what was opened and closed. */
    static class FakeSessionRepository implements SessionRepository {
        final List<CashierSession> opened = new ArrayList<>();
        final List<CashierSession> closed = new ArrayList<>();
        CashierSession openAfterFailure;
        boolean unreadable;

        @Override
        public void open(CashierSession s) {
            opened.add(s);
        }

        @Override
        public void close(CashierSession s) {
            closed.add(s);
        }

        @Override
        public Optional<CashierSession> findOpen() {
            if (unreadable) {
                throw new StorageException("local database cannot be read");
            }
            return Optional.ofNullable(openAfterFailure);
        }
    }

    /** Settings with the values a test needs. */
    static class FakeSettings implements SettingsRepository {
        Settings settings = new Settings(new java.math.BigDecimal("0.10"));

        @Override
        public Settings current() {
            return settings;
        }
    }

    /** Cash drawer fake: remembers the reason and the employee of every opening. */
    static class FakeDrawer implements CashDrawer {
        final List<String> openings = new ArrayList<>();
        DrawerStatus answer = DrawerStatus.OPENED;

        @Override
        public DrawerStatus open(DrawerReason reason, String employeeID) {
            openings.add(reason + ":" + employeeID);
            return answer;
        }
    }

    /** EventLog that keeps the warnings in memory (as RecordingEventLog of the adapters keeps failed attempts). */
    static class RecordingLog extends EventLog {
        final List<String> warnings = new ArrayList<>();

        @Override
        public synchronized void logWarning(String message, String details) {
            warnings.add(message + (details == null ? "" : " | " + details));
        }
    }

    /** StoreSyncJob that only counts the calls of start() (the real one schedules the periodic jobs). */
    static class CountingSyncJob extends StoreSyncJob {
        int starts;

        CountingSyncJob() {
            super(fake(java.util.concurrent.ScheduledExecutorService.class, answers()),
                    fake(com.newera.pos.application.interfaces.StoreDatabaseSync.class, answers()),
                    new AccountingSender(fake(java.util.concurrent.ScheduledExecutorService.class, answers()),
                            fake(com.newera.pos.application.interfaces.AccountingQueue.class, answers()),
                            fake(com.newera.pos.application.interfaces.AccountingSystem.class, answers()),
                            new EventLog(), java.time.Clock.systemUTC()),
                    new EventLog(), java.time.Clock.systemUTC(),
                    com.newera.pos.application.interfaces.SystemStatusBoard.NONE);
        }

        @Override
        public void start() {
            starts++;
        }
    }

    /** Product catalog that says whether it is available. */
    static class FakeCatalog extends ProductCatalog {
        boolean available = true;

        @Override
        public boolean isAvailable() {
            return available;
        }
    }
}
