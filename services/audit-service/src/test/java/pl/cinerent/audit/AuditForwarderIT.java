package pl.cinerent.audit;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;

/** FR-30: an event of any business topic lands in audit.events with its company and source topic. */
@SpringBootTest
@Testcontainers
class AuditForwarderIT {

    @Container
    static final KafkaContainer KAFKA = new KafkaContainer("apache/kafka:4.2.2");

    @DynamicPropertySource
    static void kafka(DynamicPropertyRegistry registry) {
        registry.add("spring.kafka.bootstrap-servers", KAFKA::getBootstrapServers);
    }

    @Autowired
    private KafkaTemplate<String, String> kafka;

    @Test
    void rentalEventIsCopiedToTheAuditLog() throws Exception {
        String body = "{\"type\":\"CopyReturned\",\"companyId\":1,\"data\":{\"barcode\":\"" + UUID.randomUUID() + "\"}}";
        ProducerRecord<String, String> event = new ProducerRecord<>("rental.events", "3:7", body);
        event.headers().add("company-id", "1".getBytes(StandardCharsets.UTF_8));
        kafka.send(event).get();

        try (KafkaConsumer<String, String> consumer = new KafkaConsumer<>(Map.<String, Object>of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA.getBootstrapServers(),
                ConsumerConfig.GROUP_ID_CONFIG, "audit-test",
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest"),
                new StringDeserializer(), new StringDeserializer())) {
            consumer.subscribe(List.of(AuditConfig.AUDIT_TOPIC));
            ConsumerRecord<String, String> copy = poll(consumer, body);

            assertThat(copy.key()).isEqualTo("1");
            assertThat(new String(copy.headers().lastHeader(AuditForwarder.SOURCE_TOPIC_HEADER).value(),
                StandardCharsets.UTF_8)).isEqualTo("rental.events");
        }
    }

    private static ConsumerRecord<String, String> poll(KafkaConsumer<String, String> consumer, String body) {
        long deadline = System.currentTimeMillis() + 30_000;
        while (System.currentTimeMillis() < deadline) {
            for (ConsumerRecord<String, String> r : consumer.poll(Duration.ofMillis(500))) {
                if (r.value().equals(body)) {
                    return r;
                }
            }
        }
        throw new AssertionError("Event not found in " + AuditConfig.AUDIT_TOPIC);
    }
}
