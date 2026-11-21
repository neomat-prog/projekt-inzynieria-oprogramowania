package pl.cinerent.customers;

import java.util.List;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pl.cinerent.common.db.DomainException;
import pl.cinerent.common.db.ErrorCode;
import pl.cinerent.rentals.RentalRepository;

@RestController
@RequestMapping("/api/customers")
public class CustomerController {

    private final CustomerRepository customers;
    private final RentalRepository rentals;

    public CustomerController(CustomerRepository customers, RentalRepository rentals) {
        this.customers = customers;
        this.rentals = rentals;
    }

    /** UC-02 step 1: the clerk scans the customer card. */
    @GetMapping("/by-card/{cardNo}")
    @Transactional(readOnly = true)
    public CustomerDetails byCard(@PathVariable String cardNo) {
        CustomerView customer = customers.findByCard(cardNo)
            .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Customer card not found: " + cardNo));
        return details(customer);
    }

    @GetMapping("/{customerId}")
    @Transactional(readOnly = true)
    public CustomerDetails byId(@PathVariable long customerId) {
        CustomerView customer = customers.findById(customerId)
            .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Customer not found: " + customerId));
        return details(customer);
    }

    @GetMapping
    public List<CustomerView> search(@RequestParam("q") String query) {
        if (query == null || query.trim().length() < 2) {
            return List.of();
        }
        return customers.search(query);
    }

    private CustomerDetails details(CustomerView customer) {
        return new CustomerDetails(customer,
            rentals.findOpenItems(customer.customerId()),
            customers.findReservations(customer.customerId(), "READY"));
    }
}
