package pl.cinerent.rentals;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Counter: check-out, check-in and overdue items (IP report, class diagram). */
@RestController
@RequestMapping("/api")
public class RentalController {

    private final RentalService service;

    public RentalController(RentalService service) {
        this.service = service;
    }

    @PostMapping("/rentals")
    @ResponseStatus(HttpStatus.CREATED)
    public CheckOutResponse checkOut(@Valid @RequestBody CheckOutRequest request) {
        return service.checkOut(request);
    }

    @PostMapping("/returns")
    public CheckInResponse checkIn(@Valid @RequestBody CheckInRequest request) {
        return service.checkIn(request.barcode(), request.damaged());
    }

    @GetMapping("/overdue")
    public List<OverdueItem> overdue(@RequestParam(required = false) Long storeId) {
        return service.findOverdue(storeId);
    }
}
