package pl.cinerent.testsupport;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;

/** Reads a topic from the beginning in a group of its own, so it sees every event of the test. */
public class TopicReader implements AutoCloseable {

    private final KafkaConsumer<String, String> consumer;
    private final String topic;
    // every record read so far: an await may read past the record a later await is looking for
    private final List<ConsumerRecord<String, String>> seen = new ArrayList<>();

    public TopicReader(String bootstrapServers, String topic) {
        this.topic = topic;
        this.consumer = new KafkaConsumer<>(Map.<String, Object>of(
            ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers,
            ConsumerConfig.GROUP_ID_CONFIG, "test-" + UUID.randomUUID(),
            ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest"),
            new StringDeserializer(), new StringDeserializer());
        consumer.subscribe(List.of(topic));
    }

    /** First record that matches, waiting up to 30 seconds. */
    public ConsumerRecord<String, String> await(Predicate<ConsumerRecord<String, String>> matches) {
        for (ConsumerRecord<String, String> record : seen) {
            if (matches.test(record)) {
                return record;
            }
        }
        long deadline = System.currentTimeMillis() + 30_000;
        while (System.currentTimeMillis() < deadline) {
            for (ConsumerRecord<String, String> record : consumer.poll(Duration.ofMillis(500))) {
                seen.add(record);
                if (matches.test(record)) {
                    return record;
                }
            }
        }
        throw new AssertionError("No matching record in " + topic + " within 30 s");
    }

    @Override
    public void close() {
        consumer.close();
    }
}
