package pl.cinerent.payments;

import java.math.BigDecimal;
import java.util.List;

public record LateFeePaymentResponse(long customerId, BigDecimal amountPaid, List<Long> paymentIds) {
}
