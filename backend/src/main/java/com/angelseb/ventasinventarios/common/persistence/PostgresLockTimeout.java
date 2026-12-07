package com.angelseb.ventasinventarios.common.persistence;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
public class PostgresLockTimeout {

    private final JdbcTemplate jdbc;

    public PostgresLockTimeout(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void apply(long milliseconds) {
        jdbc.queryForObject("select set_config('lock_timeout', ?, true)", String.class, milliseconds + "ms");
    }
}
