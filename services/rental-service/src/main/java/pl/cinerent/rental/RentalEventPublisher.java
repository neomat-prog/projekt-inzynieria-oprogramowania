package pl.cinerent.rental;

import java.util.HashMap;
import java.util.Map;
import org.springframework.stereotype.Component;
import pl.cinerent.common.events.DomainEvent;
import pl.cinerent.common.events.EventPublisher;
import pl.cinerent.common.events.EventTypes;
import pl.cinerent.common.events.Topics;
import pl.cinerent.rental.model.CopyStatus;
import pl.cinerent.rental.model.RentalItem;

/**
 * Events of the counter. The key is store and movie, so all events about copies of one movie in
 * one store land in the same partition and catalog-service reads them in order (DEP-10).
 */
@Component
public class RentalEventPublisher {

    private final EventPublisher events;

    public RentalEventPublisher(EventPublisher events) {
        this.events = events;
    }

    public void copyRentedOut(RentalItem item, long storeId, long companyId) {
        events.publish(Topics.RENTAL, key(storeId, item),
            DomainEvent.of(EventTypes.RENTAL_CHECKED_OUT, companyId, data(item, storeId)));
    }

    /**
     * A return after the due date also means LateFeeCharged; a returned copy that went to the first
     * person in the queue also means ReservationReady (FR-18).
     */
    public void copyReturned(RentalItem item, long storeId, long companyId) {
        Map<String, Object> data = data(item, storeId);
        data.put("lateFee", item.lateFee());
        events.publish(Topics.RENTAL, key(storeId, item), DomainEvent.of(EventTypes.COPY_RETURNED, companyId, data));
        if (item.lateFee().signum() > 0) {
            events.publish(Topics.RENTAL, key(storeId, item),
                DomainEvent.of(EventTypes.LATE_FEE_CHARGED, companyId, data));
        }
        if (item.copy().status() == CopyStatus.RESERVED) {
            events.publish(Topics.RESERVATION, key(storeId, item),
                DomainEvent.of(EventTypes.RESERVATION_READY, companyId, data(item, storeId)));
        }
    }

    private static String key(long storeId, RentalItem item) {
        return storeId + ":" + item.movieId();
    }

    private static Map<String, Object> data(RentalItem item, long storeId) {
        Map<String, Object> data = new HashMap<>();
        data.put("rentalId", item.rentalId());
        data.put("copyId", item.copy().id());
        data.put("barcode", item.copy().barcode());
        data.put("movieId", item.movieId());
        data.put("storeId", storeId);
        data.put("customerId", item.customerId());
        data.put("copyStatus", item.copy().status().name());
        return data;
    }
}
