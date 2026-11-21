package pl.cinerent.catalog;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pl.cinerent.common.db.DomainException;
import pl.cinerent.common.db.ErrorCode;
import pl.cinerent.common.security.CurrentUser;

/**
 * Catalogue of the portal of one company for guests (FR-01 … FR-03). The company in the
 * path becomes the VPD context of the request (CompanyContextDataSource).
 */
@RestController
@RequestMapping("/api/public/companies/{companyId}")
public class PublicCatalogController {

    private final CatalogRepository catalog;

    public PublicCatalogController(CatalogRepository catalog) {
        this.catalog = catalog;
    }

    @GetMapping("/movies")
    public List<MovieSummary> search(@PathVariable long companyId, HttpServletRequest request,
                                     @RequestParam(required = false) String q,
                                     @RequestParam(required = false) Long genreId,
                                     @RequestParam(required = false) Long storeId,
                                     @RequestParam(defaultValue = "false") boolean available) {
        useCompany(request, companyId);
        return catalog.search(new CatalogSearch(q, genreId, storeId, null, available));
    }

    @GetMapping("/movies/{movieId}")
    public MovieDetails details(@PathVariable long companyId, @PathVariable long movieId,
                                HttpServletRequest request) {
        useCompany(request, companyId);
        return catalog.findDetails(movieId)
            .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Movie not found: " + movieId));
    }

    @GetMapping("/stores")
    public List<Store> stores(@PathVariable long companyId, HttpServletRequest request) {
        useCompany(request, companyId);
        return catalog.stores();
    }

    @GetMapping("/genres")
    public List<Genre> genres() {
        return catalog.genres();
    }

    private static void useCompany(HttpServletRequest request, long companyId) {
        request.setAttribute(CurrentUser.PUBLIC_COMPANY_ATTRIBUTE, companyId);
    }
}
