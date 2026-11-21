package pl.cinerent.catalog;

import java.util.List;

/** FR-03: movie card. */
public record MovieDetails(MovieSummary movie, String description, List<Credit> credits,
                           List<Availability> availability) {
}
