package com.gullygram.backend.config;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

@Configuration
public class DatabaseMigrationConfig {

    private static final Logger log = LoggerFactory.getLogger(DatabaseMigrationConfig.class);
    private final JdbcTemplate jdbc;

    public DatabaseMigrationConfig(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @PostConstruct
    public void runPendingMigrations() {
        addColumnIfNotExists("huddle", "qr_token", "VARCHAR(64)");
        addColumnIfNotExists("huddle", "qr_expires_at", "TIMESTAMP");
        addColumnIfNotExists("huddle_participant", "checked_in", "BOOLEAN NOT NULL DEFAULT FALSE");
        addColumnIfNotExists("huddle_participant", "checked_in_at", "TIMESTAMP");
    }

    private void addColumnIfNotExists(String table, String column, String definition) {
        try {
            jdbc.execute(String.format(
                "ALTER TABLE %s ADD COLUMN IF NOT EXISTS %s %s", table, column, definition));
            log.info("Column {}.{} ensured", table, column);
        } catch (Exception e) {
            log.warn("Could not add column {}.{}: {}", table, column, e.getMessage());
        }
    }
}
