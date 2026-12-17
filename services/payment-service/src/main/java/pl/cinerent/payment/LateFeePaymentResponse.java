package pl.cinerent.payment;

import java.math.BigDecimal;
import java.util.List;

public record LateFeePaymentResponse(long customerId, BigDecimal amountPaid, List<Long> paymentIds) {
}
