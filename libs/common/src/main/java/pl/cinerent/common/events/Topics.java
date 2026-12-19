package pl.cinerent.common.events;

import java.util.List;

/** Kafka topics, one per business area (IP report, section 6.6). */
public final class Topics {

    public static final String ACCOUNT = "account.events";
    public static final String CUSTOMER = "customer.events";
    public static final String RESERVATION = "reservation.events";
    public static final String RENTAL = "rental.events";
    public static final String PAYMENT = "payment.events";
    /** Every event copied by audit-service, kept for 2 years (NFR-14). */
    public static final String AUDIT = "audit.events";

    /** Topics of business events, i.e. everything audit-service copies. */
    public static final List<String> DOMAIN = List.of(ACCOUNT, CUSTOMER, RESERVATION, RENTAL, PAYMENT);

    private Topics() {
    }
}
