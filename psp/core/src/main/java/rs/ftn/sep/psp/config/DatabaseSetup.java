package rs.ftn.sep.psp.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** Posle kreiranja šeme: sekvenca za STAN i zaštita audit loga od izmene (PCI DSS 10.3.2). */
@Slf4j
@Component
@Order(0)
@RequiredArgsConstructor
public class DatabaseSetup implements ApplicationRunner {

    private final JdbcTemplate jdbc;

    @Override
    public void run(ApplicationArguments args) {
        jdbc.execute("create sequence if not exists stan_seq");
        jdbc.execute("revoke update, delete, truncate on table audit_log from current_user");
        log.info("audit_log: aplikacija sme samo INSERT i SELECT");
    }
}
