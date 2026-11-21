package pl.cinerent.payments;

import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** FR-25: payment of late fees at the counter; unblocks check-out (RB-08). */
@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private final PaymentRepository payments;

    public PaymentController(PaymentRepository payments) {
        this.payments = payments;
    }

    @PostMapping("/late-fees")
    @Transactional
    public LateFeePaymentResponse payLateFees(@Valid @RequestBody LateFeePaymentRequest request) {
        BigDecimal total = BigDecimal.ZERO;
        List<Long> ids = new ArrayList<>();
        for (PaymentRepository.UnpaidLateFee fee : payments.findUnpaidLateFees(request.customerId())) {
            ids.add(payments.pay(fee.rentalId(), fee.amount(), request.method(), PaymentType.LATE_FEE));
            total = total.add(fee.amount());
        }
        return new LateFeePaymentResponse(request.customerId(), total, ids);
    }
}
