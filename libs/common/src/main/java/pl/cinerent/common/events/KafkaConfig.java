package pl.cinerent.common.events;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.config.TopicConfig;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

/**
 * Topics are created at start-up if they do not exist. Events are kept for 30 days, the audit
 * log for 2 years. A record that fails three times goes to the topic with the suffix .dlq.
 */
@Configuration
public class KafkaConfig {

    private static final Duration EVENTS_RETENTION = Duration.ofDays(30);
    private static final Duration AUDIT_RETENTION = Duration.ofDays(730);

    @Bean
    public KafkaAdmin.NewTopics cinerentTopics(@Value("${cinerent.kafka.partitions:1}") int partitions,
                                               @Value("${cinerent.kafka.replicas:1}") short replicas) {
        List<NewTopic> topics = new ArrayList<>();
        for (String name : Topics.DOMAIN) {
            topics.add(topic(name, partitions, replicas, EVENTS_RETENTION));
        }
        topics.add(topic(Topics.AUDIT, partitions, replicas, AUDIT_RETENTION));
        return new KafkaAdmin.NewTopics(topics.toArray(NewTopic[]::new));
    }

    @Bean
    public DefaultErrorHandler kafkaErrorHandler(KafkaTemplate<String, String> kafka) {
        var deadLetter = new DeadLetterPublishingRecoverer(kafka,
            (record, error) -> new TopicPartition(record.topic() + ".dlq", -1));
        return new DefaultErrorHandler(deadLetter, new FixedBackOff(1000L, 2L));
    }

    private static NewTopic topic(String name, int partitions, short replicas, Duration retention) {
        return TopicBuilder.name(name)
            .partitions(partitions)
            .replicas(replicas)
            .config(TopicConfig.RETENTION_MS_CONFIG, Long.toString(retention.toMillis()))
            .build();
    }
}
