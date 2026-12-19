package pl.cinerent.audit;

import java.time.Duration;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.config.TopicConfig;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

@Configuration
public class AuditConfig {

    static final String AUDIT_TOPIC = "audit.events";

    /** NFR-14: the audit log is kept for 2 years. */
    @Bean
    public NewTopic auditTopic(@Value("${cinerent.kafka.partitions:1}") int partitions,
                               @Value("${cinerent.kafka.replicas:1}") short replicas) {
        return TopicBuilder.name(AUDIT_TOPIC)
            .partitions(partitions)
            .replicas(replicas)
            .config(TopicConfig.RETENTION_MS_CONFIG, Long.toString(Duration.ofDays(730).toMillis()))
            .build();
    }

    @Bean
    public DefaultErrorHandler kafkaErrorHandler(KafkaTemplate<String, String> kafka) {
        var deadLetter = new DeadLetterPublishingRecoverer(kafka,
            (record, error) -> new TopicPartition(record.topic() + ".dlq", -1));
        return new DefaultErrorHandler(deadLetter, new FixedBackOff(1000L, 2L));
    }
}
