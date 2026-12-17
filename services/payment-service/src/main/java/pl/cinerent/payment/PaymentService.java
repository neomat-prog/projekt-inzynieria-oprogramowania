package pl.cinerent.payment;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.cinerent.common.events.DomainEvent;
import pl.cinerent.common.events.EventPublisher;
import pl.cinerent.common.events.EventTypes;
import pl.cinerent.common.events.Topics;
import pl.cinerent.common.security.CurrentUser;

/** FR-25: payment of all late fees of a customer at the counter; it unblocks check-out (RB-08). */
@Service
public class PaymentService {

    private final PaymentRepository payments;
    private final EventPublisher events;

    public PaymentService(PaymentRepository payments, EventPublisher events) {
        this.payments = payments;
        this.events = events;
    }

    @Transactional
    public LateFeePaymentResponse payLateFees(LateFeePaymentRequest request) {
        BigDecimal total = BigDecimal.ZERO;
        List<Long> ids = new ArrayList<>();
        for (PaymentRepository.UnpaidLateFee fee : payments.findUnpaidLateFees(request.customerId())) {
            long paymentId = payments.pay(fee.rentalId(), fee.amount(), request.method(), PaymentType.LATE_FEE);
            ids.add(paymentId);
            total = total.add(fee.amount());
            events.publish(Topics.PAYMENT, Long.toString(request.customerId()), DomainEvent.of(
                EventTypes.PAYMENT_REGISTERED, CurrentUser.companyIdOrNull(), Map.of(
                    "paymentId", paymentId,
                    "rentalId", fee.rentalId(),
                    "customerId", request.customerId(),
                    "amount", fee.amount(),
                    "type", PaymentType.LATE_FEE.name())));
        }
        return new LateFeePaymentResponse(request.customerId(), total, ids);
    }
}
