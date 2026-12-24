package pl.cinerent.rental.inventory;

import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.cinerent.common.db.DomainException;
import pl.cinerent.common.db.ErrorCode;
import pl.cinerent.common.events.DomainEvent;
import pl.cinerent.common.events.EventPublisher;
import pl.cinerent.common.events.EventTypes;
import pl.cinerent.common.events.Topics;
import pl.cinerent.common.security.CurrentUser;
import pl.cinerent.rental.inventory.InventoryRepository.Copy;

/**
 * Process P8 (purchase of copies, price list) for a store manager. Copies and the price list are
 * changed by PKG_INVENTORY; the events go to rental.events, where catalog-service drops the cached
 * availability of the movie.
 */
@Service
public class InventoryService {

    private final InventoryRepository inventory;
    private final EventPublisher events;

    public InventoryService(InventoryRepository inventory, EventPublisher events) {
        this.inventory = inventory;
        this.events = events;
    }

    @Transactional
    public Copy addCopy(NewCopy request) {
        inventory.addCopy(request);
        Copy copy = find(request.barcode());
        publish(EventTypes.COPY_ADDED, copy);
        return copy;
    }

    @Transactional
    public Copy moveCopy(String barcode, long storeId) {
        Copy before = find(barcode);
        inventory.moveCopy(before.copyId(), storeId);
        Copy after = find(barcode);
        publish(EventTypes.COPY_MOVED, before);
        publish(EventTypes.COPY_MOVED, after);
        return after;
    }

    @Transactional
    public long addPriceVersion(NewPriceVersion request) {
        long id = inventory.addPriceVersion(request);
        events.publish(Topics.RENTAL, request.formatCode(), DomainEvent.of(EventTypes.PRICE_LIST_CHANGED,
            CurrentUser.companyIdOrNull(), Map.of(
                "priceListId", id,
                "formatCode", request.formatCode(),
                "newRelease", request.newRelease(),
                "validFrom", request.validFrom().toString())));
        return id;
    }

    private Copy find(String barcode) {
        return inventory.copyByBarcode(barcode)
            .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Copy not found: " + barcode));
    }

    /** Key as in RentalEventPublisher: the events about one shelf stay in order. */
    private void publish(String type, Copy copy) {
        events.publish(Topics.RENTAL, copy.storeId() + ":" + copy.movieId(), DomainEvent.of(type,
            CurrentUser.companyIdOrNull(), Map.of(
                "copyId", copy.copyId(),
                "barcode", copy.barcode(),
                "movieId", copy.movieId(),
                "storeId", copy.storeId())));
    }
}
