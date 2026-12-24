package pl.cinerent.rental.inventory;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pl.cinerent.rental.inventory.InventoryRepository.Copy;
import pl.cinerent.rental.inventory.InventoryRepository.PriceVersion;
import pl.cinerent.rental.inventory.InventoryRepository.Store;

/** Administration panel of a store manager: copies, stores and the price list (FR-06 to FR-08). */
@RestController
@RequestMapping("/api/inventory")
public class InventoryController {

    public record MoveRequest(@NotNull Long storeId) {
    }

    private final InventoryService service;
    private final InventoryRepository inventory;

    public InventoryController(InventoryService service, InventoryRepository inventory) {
        this.service = service;
        this.inventory = inventory;
    }

    @GetMapping("/stores")
    public List<Store> stores() {
        return inventory.stores();
    }

    @GetMapping("/copies")
    public List<Copy> copies(@RequestParam(required = false) Long storeId, @RequestParam(required = false) String q) {
        return inventory.copies(storeId, q);
    }

    @PostMapping("/copies")
    @ResponseStatus(HttpStatus.CREATED)
    public Copy addCopy(@Valid @RequestBody NewCopy request) {
        return service.addCopy(request);
    }

    @PostMapping("/copies/{barcode}/move")
    public Copy moveCopy(@PathVariable String barcode, @Valid @RequestBody MoveRequest request) {
        return service.moveCopy(barcode, request.storeId());
    }

    @GetMapping("/price-list")
    public List<PriceVersion> priceList() {
        return inventory.priceList();
    }

    @PostMapping("/price-list")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Long> addPriceVersion(@Valid @RequestBody NewPriceVersion request) {
        return Map.of("priceListId", service.addPriceVersion(request));
    }
}
