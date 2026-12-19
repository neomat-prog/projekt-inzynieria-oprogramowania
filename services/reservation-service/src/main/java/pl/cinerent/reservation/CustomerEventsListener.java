package pl.cinerent.reservation;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import pl.cinerent.common.db.CompanyContext;
import pl.cinerent.common.events.DomainEvent;
import pl.cinerent.common.events.EventReader;
import pl.cinerent.common.events.EventTypes;
import pl.cinerent.common.events.Topics;

/**
 * A blocked customer loses their reservations. The listener runs outside any HTTP request, so it
 * sets the company of the event itself; without it VPD would hide every row (DEP-11).
 */
@Component
public class CustomerEventsListener {

    private static final Logger log = LoggerFactory.getLogger(CustomerEventsListener.class);

    private final ReservationService reservations;
    private final EventReader reader;

    public CustomerEventsListener(ReservationService reservations, EventReader reader) {
        this.reservations = reservations;
        this.reader = reader;
    }

    @KafkaListener(topics = Topics.CUSTOMER)
    public void onCustomerEvent(String payload) {
        DomainEvent event = reader.read(payload);
        if (!EventTypes.CUSTOMER_BLOCKED.equals(event.type()) || event.companyId() == null) {
            return;
        }
        long customerId = event.longValue("customerId");
        int cancelled = CompanyContext.callAs(event.companyId(),
            () -> reservations.cancelAllFor(customerId, event.companyId()));
        log.info("Customer {} blocked: {} reservations cancelled", customerId, cancelled);
    }
}
