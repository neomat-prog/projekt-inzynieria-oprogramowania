package pl.cinerent.notification;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import pl.cinerent.common.events.Topics;

/**
 * Sends the queued e-mails when another service reports a change: a reservation (confirmed or
 * ready), a returned copy that went to the queue, a payment, a new account to activate. The
 * e-mail itself was queued in the database, so a repeated event sends nothing twice.
 */
@Component
public class NotificationEventsListener {

    private final NotificationJob job;

    public NotificationEventsListener(NotificationJob job) {
        this.job = job;
    }

    @KafkaListener(topics = {Topics.RESERVATION, Topics.RENTAL, Topics.PAYMENT, Topics.CUSTOMER})
    public void onEvent(String payload) {
        job.run();
    }
}
