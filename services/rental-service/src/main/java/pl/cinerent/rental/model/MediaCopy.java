package pl.cinerent.rental.model;

public record MediaCopy(long id, String barcode, CopyStatus status) {
}
