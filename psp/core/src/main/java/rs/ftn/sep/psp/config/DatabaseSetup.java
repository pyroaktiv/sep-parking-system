package rs.ftn.sep.psp.config;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** Posle kreiranja šeme: sekvenca za STAN. */
@Component
@Order(0)
@RequiredArgsConstructor
public class DatabaseSetup implements ApplicationRunner {

    private final JdbcTemplate jdbc;

    @Override
    public void run(ApplicationArguments args) {
        jdbc.execute("create sequence if not exists stan_seq");
    }
}
