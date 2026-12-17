package pl.cinerent.common.events;

import java.time.Instant;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Event published to Kafka as JSON. The services know each other only through these events:
 * the type says what happened, data carries the identifiers the receivers need.
 */
public record DomainEvent(String type, Long companyId, Map<String, Object> data, Instant occurredAt) {

    public DomainEvent {
        data = data == null ? Map.of() : Collections.unmodifiableMap(new HashMap<>(data));
    }

    public static DomainEvent of(String type, Long companyId, Map<String, Object> data) {
        return new DomainEvent(type, companyId, data, Instant.now());
    }

    public long longValue(String name) {
        Object value = data.get(name);
        if (value == null) {
            throw new IllegalArgumentException("Event " + type + " has no " + name);
        }
        return value instanceof Number n ? n.longValue() : Long.parseLong(value.toString());
    }

    public String text(String name) {
        Object value = data.get(name);
        return value == null ? null : value.toString();
    }
}
