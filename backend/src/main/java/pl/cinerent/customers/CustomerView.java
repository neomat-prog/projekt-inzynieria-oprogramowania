package pl.cinerent.customers;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Customer as seen at the counter (view V_CUSTOMER with derived age and balance). */
public record CustomerView(long customerId,
                           String cardNo,
                           String firstName,
                           String lastName,
                           String email,
                           String phoneNumber,
                           LocalDate birthDate,
                           int age,
                           boolean blocked,
                           BigDecimal unpaidLateFees,
                           BigDecimal outstandingBalance,
                           int openItems,
                           int readyReservations) {
}
