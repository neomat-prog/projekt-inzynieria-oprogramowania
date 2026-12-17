package pl.cinerent.reservation;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reservations")
public class ReservationController {

    private final ReservationService service;

    public ReservationController(ReservationService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ReservationView reserve(@Valid @RequestBody ReserveRequest request) {
        return service.reserve(request);
    }

    @GetMapping
    public List<ReservationView> list(@RequestParam(required = false) Long customerId) {
        return service.forCustomer(customerId);
    }

    @PostMapping("/{reservationId}/cancel")
    public ReservationView cancel(@PathVariable long reservationId) {
        return service.cancel(reservationId);
    }
}
