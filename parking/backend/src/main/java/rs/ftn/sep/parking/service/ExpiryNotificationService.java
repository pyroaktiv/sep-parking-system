package rs.ftn.sep.parking.service;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import rs.ftn.sep.parking.config.ParkingProperties;
import rs.ftn.sep.parking.model.ParkingSession;
import rs.ftn.sep.parking.repository.ParkingSessionRepository;

@Slf4j
@Service
@RequiredArgsConstructor
public class ExpiryNotificationService {

    private static final DateTimeFormatter TIME =
            DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.of("Europe/Belgrade"));

    private final ParkingSessionRepository sessions;
    private final ExtensionService extensionService;
    private final JavaMailSender mailSender;
    private final ParkingProperties properties;

    @Scheduled(fixedDelay = 10_000, initialDelay = 10_000)
    public void notifyExpiring() {
        Instant now = Instant.now();
        for (ParkingSession session : sessions.findToNotify(now, now.plus(properties.notifyBefore()))) {
            try {
                mailSender.send(message(session));
            } catch (MailException e) {
                log.warn("Obaveštenje za sesiju {} nije poslato: {}", session.getId(), e.getMessage());
                continue;
            }
            sessions.markNotified(session.getId(), session.getEndsAt(), Instant.now());
        }
    }

    private SimpleMailMessage message(ParkingSession session) {
        String endsAt = TIME.format(session.getEndsAt());
        String text = "Parking uskoro ističe.\n\n"
                + "Vozilo: " + session.getPlate() + "\n"
                + "Zona: " + session.getParkingArea().getName() + "\n"
                + "Ističe u: " + endsAt + "\n";
        if (extensionService.findOffer(session).isPresent()) {
            text += "\nParking možete da produžite do isteka: " + properties.publicUrl() + "/\n";
        }
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(properties.mailFrom());
        message.setTo(session.getUser().getUsername());
        message.setSubject("Parking za " + session.getPlate() + " ističe u " + endsAt);
        message.setText(text);
        return message;
    }
}
