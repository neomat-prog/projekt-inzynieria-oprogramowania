package pl.cinerent.common.events;

import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/** Reads the JSON body of a record from a *.events topic. */
@Component
public class EventReader {

    private final JsonMapper json;

    public EventReader(JsonMapper json) {
        this.json = json;
    }

    public DomainEvent read(String payload) {
        return json.readValue(payload, DomainEvent.class);
    }
}
