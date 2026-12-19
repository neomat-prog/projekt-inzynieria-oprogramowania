package pl.cinerent.customer;

import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.cinerent.common.db.DomainException;
import pl.cinerent.common.db.ErrorCode;
import pl.cinerent.common.events.DomainEvent;
import pl.cinerent.common.events.EventPublisher;
import pl.cinerent.common.events.EventTypes;
import pl.cinerent.common.events.Topics;
import pl.cinerent.common.security.CurrentUser;

@Service
public class CustomerService {

    private final CustomerRepository customers;
    private final EventPublisher events;

    public CustomerService(CustomerRepository customers, EventPublisher events) {
        this.customers = customers;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public CustomerDetails byCard(String cardNo) {
        CustomerView customer = customers.findByCard(cardNo)
            .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Customer card not found: " + cardNo));
        return details(customer);
    }

    @Transactional(readOnly = true)
    public CustomerDetails byId(long customerId) {
        return details(find(customerId));
    }

    /**
     * FR-14: a blocked customer cannot rent or reserve. reservation-service cancels the
     * reservations of the customer when it receives CustomerBlocked.
     */
    @Transactional
    public CustomerView setBlocked(long customerId, boolean blocked) {
        customers.setBlocked(customerId, blocked);
        CustomerView customer = find(customerId);
        events.publish(Topics.CUSTOMER, Long.toString(customerId), DomainEvent.of(
            blocked ? EventTypes.CUSTOMER_BLOCKED : EventTypes.CUSTOMER_UNBLOCKED,
            CurrentUser.companyIdOrNull(), Map.of("customerId", customerId)));
        return customer;
    }

    private CustomerView find(long customerId) {
        return customers.findById(customerId)
            .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Customer not found: " + customerId));
    }

    private CustomerDetails details(CustomerView customer) {
        return new CustomerDetails(customer,
            customers.findOpenItems(customer.customerId()),
            customers.findReservations(customer.customerId(), "READY"));
    }
}
