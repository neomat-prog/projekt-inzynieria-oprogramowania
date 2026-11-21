package pl.cinerent.catalog;

/** FR-03: copies of a movie in one store and format (view V_AVAILABILITY). */
public record Availability(long storeId, String storeName, String formatCode,
                           int totalCopies, int availableCopies) {
}
