package pl.cinerent.payment;

import jakarta.validation.constraints.NotNull;

public record LateFeePaymentRequest(@NotNull Long customerId, @NotNull PaymentMethod method) {
}
