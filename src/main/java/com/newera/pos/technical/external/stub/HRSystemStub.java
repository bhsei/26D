package com.newera.pos.technical.external.stub;

import com.newera.pos.application.interfaces.EmployeeCheck;
import com.newera.pos.application.interfaces.EmployeeEntry;
import com.newera.pos.application.interfaces.EmployeeListResult;
import com.newera.pos.application.interfaces.HRSystem;
import com.newera.pos.domain.store.EmployeeRole;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Stub of the HR System (DC-01, IR-08, IR-09). The real HR System is out of the scope of the project.
 *
 * <p>It starts with the employees of the test data (tests/resources/db): {@code E-100} Test Cashier, PIN 1234,
 * and {@code E-200} Test Manager, PIN 9999, both active; and {@code E-300} Former Cashier, PIN 1111, not active.
 * The PINs are kept only as a salted hash (PBKDF2 with HMAC-SHA256, random 16-byte salt, Base64), as in the
 * list sent to the POS (DR-11, NFR-08).
 */
public class HRSystemStub extends SimulatedSystem implements HRSystem {

    static final int ITERATIONS = 10_000;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final Map<String, EmployeeEntry> employees = new LinkedHashMap<>();

    public HRSystemStub() {
        addEmployee("E-100", "Test Cashier", EmployeeRole.CASHIER, true, "1234");
        addEmployee("E-200", "Test Manager", EmployeeRole.STORE_MANAGER, true, "9999");
        addEmployee("E-300", "Former Cashier", EmployeeRole.CASHIER, false, "1111");
    }

    /** Adds or replaces an employee (for the tests and the demo). */
    public synchronized void addEmployee(String employeeID, String name, EmployeeRole role, boolean active, String pin) {
        byte[] salt = new byte[16];
        RANDOM.nextBytes(salt);
        String saltText = Base64.getEncoder().encodeToString(salt);
        employees.put(employeeID, new EmployeeEntry(employeeID, name, role, active, hash(pin, saltText), saltText));
    }

    @Override
    public synchronized EmployeeCheck checkEmployee(String employeeID, String pin) {
        simulateNetwork();
        EmployeeEntry entry = employees.get(employeeID);
        if (entry == null || !entry.active() || pin == null || !matches(pin, entry)) {
            return EmployeeCheck.invalid(employeeID);
        }
        return EmployeeCheck.valid(entry.employeeID(), entry.name(), entry.role());
    }

    @Override
    public synchronized EmployeeListResult employeeList() {
        simulateNetwork();
        return EmployeeListResult.ok(new ArrayList<>(employees.values()));
    }

    private static boolean matches(String pin, EmployeeEntry entry) {
        return MessageDigest.isEqual(hash(pin, entry.pinSalt()).getBytes(), entry.pinHash().getBytes());
    }

    /** Salted hash of a PIN, in the format of the employee list: PBKDF2WithHmacSHA256, 256 bits, Base64. */
    public static String hash(String pin, String salt) {
        try {
            PBEKeySpec spec = new PBEKeySpec(pin.toCharArray(), Base64.getDecoder().decode(salt), ITERATIONS, 256);
            byte[] hash = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
            return Base64.getEncoder().encodeToString(hash);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("PBKDF2WithHmacSHA256 not available", e);
        }
    }
}
