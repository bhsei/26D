package com.newera.pos.application.interfaces;

import com.newera.pos.domain.store.EmployeeRole;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * EmployeeEntry: one employee of the list sent by the HR System (system_interfaces.md §4.1, IR-09, FR-46),
 * saved in the local table {@code employee_copy} (data model). The PIN is never sent in plain text:
 * only its salted hash and the salt (DR-11, NFR-08).
 */
public record EmployeeEntry(String employeeID, String name, EmployeeRole role, boolean active,
                            String pinHash, String pinSalt) {

    /** Iterations of the PIN hash. Must be the same value as in HRSystemStub (the stub makes the hashes). */
    static final int PIN_ITERATIONS = 10_000;

    /** True for an active cashier (UC4 6c, local employee list). */
    public boolean isActiveCashier() {
        return active && role == EmployeeRole.CASHIER;
    }

    /** True for an active store manager (store manager approvals with the local list, FR-45). */
    public boolean isActiveStoreManager() {
        return active && role == EmployeeRole.STORE_MANAGER;
    }

    /**
     * Compares the PIN with the salted hash of the local list (DR-11): PBKDF2WithHmacSHA256, 256 bits, Base64,
     * as in the format of the employee list. The PIN is only compared, never stored, logged or returned (NFR-08).
     */
    public boolean pinMatches(String pin) {
        if (pin == null || pinHash == null || pinSalt == null) {
            return false;
        }
        try {
            PBEKeySpec spec = new PBEKeySpec(pin.toCharArray(), Base64.getDecoder().decode(pinSalt), PIN_ITERATIONS, 256);
            byte[] hash = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
            String hashText = Base64.getEncoder().encodeToString(hash);
            return MessageDigest.isEqual(hashText.getBytes(StandardCharsets.UTF_8), pinHash.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            return false;
        }
    }

    @Override
    public String toString() {
        return "EmployeeEntry[employeeID=" + employeeID + ", name=" + name + ", role=" + role + ", active=" + active + "]";
    }
}
