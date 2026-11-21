package pl.cinerent.catalog;

/** Row of the catalogue list (FR-01) with the number of free copies in the company. */
public record MovieSummary(long movieId,
                           String title,
                           String originalTitle,
                           int releaseYear,
                           int runtimeMin,
                           String ageRating,
                           boolean newRelease,
                           String genres,
                           String directors,
                           int availableCopies) {
}
