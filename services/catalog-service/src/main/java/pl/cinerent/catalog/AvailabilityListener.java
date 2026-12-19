package pl.cinerent.catalog;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import pl.cinerent.common.events.DomainEvent;
import pl.cinerent.common.events.EventReader;
import pl.cinerent.common.events.Topics;

/** Every rental, return or reservation of a copy changes the availability of its movie. */
@Component
public class AvailabilityListener {

    private final AvailabilityRepository availability;
    private final EventReader reader;

    public AvailabilityListener(AvailabilityRepository availability, EventReader reader) {
        this.availability = availability;
        this.reader = reader;
    }

    @KafkaListener(topics = {Topics.RENTAL, Topics.RESERVATION})
    public void onCopyChange(String payload) {
        DomainEvent event = reader.read(payload);
        if (event.companyId() != null && event.data().containsKey("movieId")) {
            availability.evict(event.companyId(), event.longValue("movieId"));
        }
    }
}
