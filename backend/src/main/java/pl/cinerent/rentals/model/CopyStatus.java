package pl.cinerent.rentals.model;

/** Status of a copy (RB-02, domain D_COPY_STATUS). */
public enum CopyStatus {
    AVAILABLE, RESERVED, RENTED, DAMAGED, IN_REPAIR, WITHDRAWN
}
