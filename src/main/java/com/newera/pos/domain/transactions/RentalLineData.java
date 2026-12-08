package com.newera.pos.domain.transactions;

import com.newera.pos.domain.payments.TenderType;
import com.newera.pos.domain.shared.Money;
import java.time.LocalDate;

/**
 * The data of the rented item shown when the rental is found for a rental return (Contract 23, S-09): rental,
 * customer, item, rental date, due date, deposit and the tender of the rental (the refund uses it, BR-08).
 */
public record RentalLineData(String rentalID, String customerID, String serialNumber, String itemName,
                             LocalDate rentalDate, LocalDate dueDate, Money deposit, TenderType tender) { }
