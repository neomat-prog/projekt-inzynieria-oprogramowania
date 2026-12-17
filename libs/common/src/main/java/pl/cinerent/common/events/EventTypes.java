package pl.cinerent.common.events;

/** Values of {@link DomainEvent#type()}. */
public final class EventTypes {

    public static final String LOGIN_FAILED = "LoginFailed";
    public static final String CUSTOMER_BLOCKED = "CustomerBlocked";
    public static final String CUSTOMER_UNBLOCKED = "CustomerUnblocked";
    public static final String RESERVATION_CREATED = "ReservationCreated";
    public static final String RESERVATION_CANCELLED = "ReservationCancelled";
    public static final String RESERVATION_READY = "ReservationReady";
    public static final String COPY_RENTED_OUT = "CopyRentedOut";
    public static final String COPY_RETURNED = "CopyReturned";
    public static final String PAYMENT_REGISTERED = "PaymentRegistered";

    private EventTypes() {
    }
}
