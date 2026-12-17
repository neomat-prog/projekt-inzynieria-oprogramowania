package pl.cinerent.audit;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.header.Header;
import org.apache.kafka.common.header.internals.RecordHeaders;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

/**
 * Copies every record of the business topics to audit.events, keyed by company, with the original
 * headers and the name of the source topic. The copy is sent synchronously: the offset of the
 * source record is committed only after the audit log has it.
 */
@Component
public class AuditForwarder {

    static final String SOURCE_TOPIC_HEADER = "source-topic";

    private final KafkaTemplate<String, String> kafka;

    public AuditForwarder(KafkaTemplate<String, String> kafka) {
        this.kafka = kafka;
    }

    @KafkaListener(topics = {"account.events", "customer.events", "reservation.events", "rental.events", "payment.events"})
    public void copy(ConsumerRecord<String, String> record)
            throws ExecutionException, InterruptedException, TimeoutException {
        Header company = record.headers().lastHeader("company-id");
        String key = company == null ? null : new String(company.value(), StandardCharsets.UTF_8);
        RecordHeaders headers = new RecordHeaders(record.headers().toArray());
        headers.add(SOURCE_TOPIC_HEADER, record.topic().getBytes(StandardCharsets.UTF_8));
        ProducerRecord<String, String> copy =
            new ProducerRecord<>(AuditConfig.AUDIT_TOPIC, null, record.timestamp(), key, record.value(), headers);
        kafka.send(copy).get(10, TimeUnit.SECONDS);
    }
}
