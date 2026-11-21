package pl.cinerent.catalog;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pl.cinerent.common.db.DomainException;
import pl.cinerent.common.db.ErrorCode;

/** Catalogue for logged-in users; availability in the stores of their company. */
@RestController
@RequestMapping("/api/catalog")
public class CatalogController {

    private final CatalogRepository catalog;

    public CatalogController(CatalogRepository catalog) {
        this.catalog = catalog;
    }

    @GetMapping("/movies")
    public List<MovieSummary> search(@RequestParam(required = false) String q,
                                     @RequestParam(required = false) Long genreId,
                                     @RequestParam(required = false) Long storeId,
                                     @RequestParam(required = false) String format,
                                     @RequestParam(defaultValue = "false") boolean available) {
        return catalog.search(new CatalogSearch(q, genreId, storeId, format, available));
    }

    @GetMapping("/movies/{movieId}")
    public MovieDetails details(@PathVariable long movieId) {
        return catalog.findDetails(movieId)
            .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Movie not found: " + movieId));
    }

    @GetMapping("/genres")
    public List<Genre> genres() {
        return catalog.genres();
    }

    @GetMapping("/stores")
    public List<Store> stores() {
        return catalog.stores();
    }
}
