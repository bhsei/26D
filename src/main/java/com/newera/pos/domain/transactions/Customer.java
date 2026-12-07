package com.newera.pos.domain.transactions;

import java.util.Objects;

/**
 * Customer: design class diagram, diagram 2 of 3 (assets/design_classes_domain.puml).
 * A customer who rents items; identified by the customerID (UC3).
 */
public class Customer {

    private final String customerID;

    public Customer(String customerID) {
        this.customerID = Objects.requireNonNull(customerID, "customerID");
    }

    public String getCustomerID() {
        return customerID;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Customer other && customerID.equals(other.customerID);
    }

    @Override
    public int hashCode() {
        return customerID.hashCode();
    }
}
