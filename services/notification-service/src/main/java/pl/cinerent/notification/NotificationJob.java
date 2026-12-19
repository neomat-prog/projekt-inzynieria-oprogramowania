package pl.cinerent.notification;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Runs the sender when an event arrives and once a minute. The periodic run sends what was queued
 * without an event (reminders of the nightly job) and what waited because the mail server was down.
 * The lock is taken outside the transaction, so a second run starts only after the first one has
 * committed and does not send the same e-mails again.
 */
@Component
public class NotificationJob {

    private final NotificationSender sender;

    public NotificationJob(NotificationSender sender) {
        this.sender = sender;
    }

    @Scheduled(fixedDelayString = "${cinerent.notifications.interval-ms:60000}",
               initialDelayString = "${cinerent.notifications.initial-delay-ms:30000}")
    public synchronized void run() {
        sender.sendPending();
    }
}
