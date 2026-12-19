package pl.cinerent.common.events;

import java.nio.charset.StandardCharsets;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import pl.cinerent.common.web.CorrelationIdFilter;
import tools.jackson.databind.json.JsonMapper;

/**
 * Publishes events to Kafka only after the database transaction has committed, so a receiver
 * never reacts to a change that was rolled back. Outside a transaction the event goes at once.
 */
@Component
public class EventPublisher {

    public static final String TYPE_HEADER = "event-type";
    public static final String COMPANY_HEADER = "company-id";

    private static final Logger log = LoggerFactory.getLogger(EventPublisher.class);

    /** Event waiting for the end of the transaction. */
    public record Outgoing(String topic, String key, DomainEvent event, String correlationId) {
    }

    private final ApplicationEventPublisher application;
    private final KafkaTemplate<String, String> kafka;
    private final JsonMapper json;

    public EventPublisher(ApplicationEventPublisher application, KafkaTemplate<String, String> kafka, JsonMapper json) {
        this.application = application;
        this.kafka = kafka;
        this.json = json;
    }

    /** @param key events with the same key keep their order (one partition) */
    public void publish(String topic, String key, DomainEvent event) {
        application.publishEvent(new Outgoing(topic, key, event, MDC.get(CorrelationIdFilter.MDC_KEY)));
    }

    @TransactionalEventListener(fallbackExecution = true)
    public void send(Outgoing out) {
        ProducerRecord<String, String> record =
            new ProducerRecord<>(out.topic(), out.key(), json.writeValueAsString(out.event()));
        header(record, TYPE_HEADER, out.event().type());
        header(record, COMPANY_HEADER, out.event().companyId() == null ? null : out.event().companyId().toString());
        header(record, CorrelationIdFilter.HEADER, out.correlationId());
        kafka.send(record).whenComplete((result, error) -> {
            if (error != null) {
                log.error("Event {} not sent to {}", out.event().type(), out.topic(), error);
            }
        });
    }

    private static void header(ProducerRecord<String, String> record, String name, String value) {
        if (value != null) {
            record.headers().add(name, value.getBytes(StandardCharsets.UTF_8));
        }
    }
}
