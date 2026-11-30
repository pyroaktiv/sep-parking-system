package rs.ftn.sep.psp.service;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** STAN (Tabela 2): šestocifreni broj iz sekvence baze, pa ga više instanci PSP-a ne dodeljuje dvaput. */
@Component
@RequiredArgsConstructor
public class StanGenerator {

    private final JdbcTemplate jdbc;

    public String next() {
        Long value = jdbc.queryForObject("select nextval('stan_seq')", Long.class);
        return String.format("%06d", value % 1_000_000);
    }
}
