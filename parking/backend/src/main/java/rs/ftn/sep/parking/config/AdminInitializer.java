package rs.ftn.sep.parking.config;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import rs.ftn.sep.parking.service.AuthService;

@Component
@RequiredArgsConstructor
public class AdminInitializer implements ApplicationRunner {

    private final AuthService authService;

    @Value("${admin_initial_password}")
    private String initialPassword;

    @Override
    public void run(ApplicationArguments args) {
        authService.createInitialAdmin(initialPassword);
    }
}
