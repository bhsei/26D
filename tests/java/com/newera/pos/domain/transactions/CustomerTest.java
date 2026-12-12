package com.newera.pos.domain.transactions;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class CustomerTest {

    // TC-UC3-17: Two customers with the same ID are the same customer
    @Test
    void customersWithTheSameIDAreEqual() {
        assertEquals(new Customer("C-001"), new Customer("C-001"));
        assertEquals(new Customer("C-001").hashCode(), new Customer("C-001").hashCode());
        assertNotEquals(new Customer("C-001"), new Customer("C-002"));
    }

    // TC-UC3-18: A customer cannot be created without an ID
    @Test
    void idIsRequired() {
        assertThrows(NullPointerException.class, () -> new Customer(null));
    }
}
