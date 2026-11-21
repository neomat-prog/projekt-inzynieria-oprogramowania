package pl.cinerent.rentals.model;

public record MediaCopy(long id, String barcode, CopyStatus status) {
}
