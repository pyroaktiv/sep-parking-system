package rs.ftn.sep.parking.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("parking")
public record ParkingProperties(String publicUrl, String mailFrom, Duration notifyBefore) {
}
