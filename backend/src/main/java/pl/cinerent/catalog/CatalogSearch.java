package pl.cinerent.catalog;

/** FR-02 filters; every field is optional. */
public record CatalogSearch(String q, Long genreId, Long storeId, String formatCode, boolean availableOnly) {
}
