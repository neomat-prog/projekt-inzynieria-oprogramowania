package pl.cinerent.customer;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/customers")
public class CustomerController {

    private final CustomerService service;
    private final CustomerRepository customers;

    public CustomerController(CustomerService service, CustomerRepository customers) {
        this.service = service;
        this.customers = customers;
    }

    /** UC-02 step 1: the clerk scans the customer card. */
    @GetMapping("/by-card/{cardNo}")
    public CustomerDetails byCard(@PathVariable String cardNo) {
        return service.byCard(cardNo);
    }

    @GetMapping("/{customerId}")
    public CustomerDetails byId(@PathVariable long customerId) {
        return service.byId(customerId);
    }

    @GetMapping
    public List<CustomerView> search(@RequestParam("q") String query) {
        if (query.strip().length() < 2) {
            return List.of();
        }
        return customers.search(query);
    }

    @PostMapping("/{customerId}/block")
    public CustomerView block(@PathVariable long customerId) {
        return service.setBlocked(customerId, true);
    }

    @PostMapping("/{customerId}/unblock")
    public CustomerView unblock(@PathVariable long customerId) {
        return service.setBlocked(customerId, false);
    }
}
