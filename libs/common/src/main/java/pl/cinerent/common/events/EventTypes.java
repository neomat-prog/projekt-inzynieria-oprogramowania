package pl.cinerent.common.events;

/** Values of {@link DomainEvent#type()}. */
public final class EventTypes {

    public static final String LOGIN_FAILED = "LoginFailed";
    public static final String CUSTOMER_BLOCKED = "CustomerBlocked";
    public static final String CUSTOMER_UNBLOCKED = "CustomerUnblocked";
    public static final String RESERVATION_CREATED = "ReservationCreated";
    public static final String RESERVATION_CANCELLED = "ReservationCancelled";
    public static final String RESERVATION_READY = "ReservationReady";
    /** One event per copy given out, so each copy keeps the order of its own events. */
    public static final String RENTAL_CHECKED_OUT = "RentalCheckedOut";
    public static final String COPY_RETURNED = "CopyReturned";
    public static final String LATE_FEE_CHARGED = "LateFeeCharged";
    public static final String PAYMENT_REGISTERED = "PaymentRegistered";
    public static final String CUSTOMER_REGISTERED = "CustomerRegistered";
    public static final String COPY_ADDED = "CopyAdded";
    public static final String COPY_MOVED = "CopyMoved";
    public static final String PRICE_LIST_CHANGED = "PriceListChanged";

    private EventTypes() {
    }
}
