package com.newera.pos.application.interfaces;

import com.newera.pos.domain.transactions.Customer;

/**
 * Answer about a customer (UC3 step 4). StoreDatabaseSync.findCustomer answers FOUND, NOT_FOUND or NOT_AVAILABLE;
 * RentalHandler.enterCustomerID answers FOUND (customer accepted), NOT_FOUND (unknown customer, 4a) or OVERDUE (BR-12).
 */
public record CustomerResult(Status status, Customer customer) {

    public enum Status { FOUND, NOT_FOUND, NOT_AVAILABLE, OVERDUE }

    public static CustomerResult found(Customer customer) {
        return new CustomerResult(Status.FOUND, customer);
    }

    public static CustomerResult notFound() {
        return new CustomerResult(Status.NOT_FOUND, null);
    }

    public static CustomerResult notAvailable() {
        return new CustomerResult(Status.NOT_AVAILABLE, null);
    }

    public static CustomerResult overdue(Customer customer) {
        return new CustomerResult(Status.OVERDUE, customer);
    }
}
