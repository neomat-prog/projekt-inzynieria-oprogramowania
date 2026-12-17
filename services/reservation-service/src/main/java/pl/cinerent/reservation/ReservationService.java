package pl.cinerent.reservation;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.cinerent.common.db.DomainException;
import pl.cinerent.common.db.ErrorCode;
import pl.cinerent.common.events.DomainEvent;
import pl.cinerent.common.events.EventPublisher;
import pl.cinerent.common.events.EventTypes;
import pl.cinerent.common.events.Topics;
import pl.cinerent.common.security.AppUser;
import pl.cinerent.common.security.AppUser.Role;
import pl.cinerent.common.security.CurrentUser;

/** FR-17 to FR-20. The queue and the copy on the shelf are handled by PKG_RESERVATION. */
@Service
public class ReservationService {

    private final ReservationRepository reservations;
    private final EventPublisher events;

    public ReservationService(ReservationRepository reservations, EventPublisher events) {
        this.reservations = reservations;
        this.events = events;
    }

    @Transactional
    public ReservationView reserve(ReserveRequest request) {
        long customerId = customerOf(request.customerId());
        long id = reservations.reserve(customerId, request.movieId(), request.storeId(), request.formatCode());
        ReservationView reservation = find(id);
        publish(EventTypes.RESERVATION_CREATED, reservation, CurrentUser.companyIdOrNull());
        return reservation;
    }

    @Transactional
    public ReservationView cancel(long reservationId) {
        ReservationView reservation = find(reservationId);
        customerOf(reservation.customerId());
        reservations.cancel(reservationId);
        ReservationView cancelled = find(reservationId);
        publish(EventTypes.RESERVATION_CANCELLED, cancelled, CurrentUser.companyIdOrNull());
        return cancelled;
    }

    @Transactional(readOnly = true)
    public List<ReservationView> forCustomer(Long customerId) {
        return reservations.findForCustomer(customerOf(customerId));
    }

    /**
     * Reaction to CustomerBlocked: the queue places and the copies on the shelf go to other
     * customers. Runs in the company context set by the caller.
     */
    @Transactional
    public int cancelAllFor(long customerId, long companyId) {
        List<Long> active = reservations.findActiveIds(customerId);
        for (long id : active) {
            reservations.cancel(id);
            publish(EventTypes.RESERVATION_CANCELLED, find(id), companyId);
        }
        return active.size();
    }

    private ReservationView find(long reservationId) {
        return reservations.findById(reservationId)
            .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Reservation not found: " + reservationId));
    }

    /** A customer acts only for themselves; an employee names the customer. */
    private static long customerOf(Long requested) {
        AppUser user = CurrentUser.require();
        if (user.role() == Role.CUSTOMER) {
            if (requested != null && !requested.equals(user.customerId())) {
                throw new DomainException(ErrorCode.FORBIDDEN, "A customer can see only their own reservations");
            }
            return user.customerId();
        }
        if (user.employeeId() == null || requested == null) {
            throw new DomainException(ErrorCode.VALIDATION, "customerId is required");
        }
        return requested;
    }

    private void publish(String type, ReservationView r, Long companyId) {
        Map<String, Object> data = new HashMap<>();
        data.put("reservationId", r.reservationId());
        data.put("customerId", r.customerId());
        data.put("movieId", r.movieId());
        data.put("storeId", r.storeId());
        data.put("status", r.status());
        events.publish(Topics.RESERVATION, r.storeId() + ":" + r.movieId(), DomainEvent.of(type, companyId, data));
    }
}
