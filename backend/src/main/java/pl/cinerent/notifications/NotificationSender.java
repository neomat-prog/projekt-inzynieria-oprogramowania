package pl.cinerent.notifications;

import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import pl.cinerent.common.config.CineRentProperties;
import pl.cinerent.common.db.PlsqlCalls;

/**
 * FR-27: sends e-mails queued by the packages and scheduler jobs (NOTIFICATION_QUEUE).
 * In Docker the messages go to Mailpit (http://localhost:8025).
 */
@Component
@ConditionalOnProperty(prefix = "cinerent.notifications", name = "enabled", havingValue = "true")
public class NotificationSender {

    private static final Logger log = LoggerFactory.getLogger(NotificationSender.class);

    private final PlsqlCalls calls;
    private final JavaMailSender mail;
    private final CineRentProperties properties;

    public NotificationSender(PlsqlCalls calls, JavaMailSender mail, CineRentProperties properties) {
        this.calls = calls;
        this.mail = mail;
        this.properties = properties;
    }

    @Scheduled(fixedDelayString = "${cinerent.notifications.interval-ms:60000}", initialDelay = 30000)
    @Transactional
    public void sendPending() {
        List<Pending> batch = calls.cursorFunction("pkg_notification.next_batch",
            (rs, i) -> new Pending(rs.getLong("notification_id"), rs.getString("recipient"),
                rs.getString("subject"), rs.getString("body")), 50);
        for (Pending p : batch) {
            try {
                SimpleMailMessage message = new SimpleMailMessage();
                message.setFrom(properties.notifications().from());
                message.setTo(p.recipient());
                message.setSubject(p.subject());
                message.setText(p.body());
                mail.send(message);
                calls.procedure("pkg_notification.mark_sent", p.id());
            } catch (MailException e) {
                log.warn("E-mail {} not sent: {}", p.id(), e.getMessage());
                return;   // the mail server is down; retry in the next run
            }
        }
    }

    private record Pending(long id, String recipient, String subject, String body) {
    }
}
