package com.gullygram.backend.config;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationVersion;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.flyway.FlywayMigrationStrategy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;
import java.util.List;

@Configuration
public class DatabaseMigrationConfig {

    private static final Logger log = LoggerFactory.getLogger(DatabaseMigrationConfig.class);

    // All migration versions that existed before Flyway was introduced on prod.
    // These are inserted into flyway_schema_history as already-applied so Flyway skips them.
    private static final List<String[]> LEGACY_MIGRATIONS = List.of(
        new String[]{"1",    "init users",                    "V1__init_users.sql"},
        new String[]{"2",    "posts and interactions",        "V2__posts_and_interactions.sql"},
        new String[]{"3",    "relationships and trust",       "V3__relationships_and_trust.sql"},
        new String[]{"4",    "add post visibility",           "V4__add_post_visibility.sql"},
        new String[]{"5",    "create messaging tables",       "V5__create_messaging_tables.sql"},
        new String[]{"6",    "create notifications",         "V6__create_notifications.sql"},
        new String[]{"8",    "add search indexes",            "V8__add_search_indexes.sql"},
        new String[]{"9",    "add marketplace events",        "V9__add_marketplace_events.sql"},
        new String[]{"10",   "create area votes",             "V10__create_area_votes.sql"},
        new String[]{"11",   "add interest aliases",          "V11__add_interest_aliases.sql"},
        new String[]{"12",   "add interest aliases",          "V12__add_interest_aliases.sql"},
        new String[]{"13",   "create huddle table",           "V13__create_huddle_table.sql"},
        new String[]{"14",   "create karma tables",           "V14__create_karma_tables.sql"},
        new String[]{"14.1", "algo fix vibe tags",            "V14_1__algo_fix_vibe_tags.sql"},
        new String[]{"14.2", "fix source type",               "V14_2__fix_source_type.sql"},
        new String[]{"15",   "add karma score to users",      "V15__add_karma_score_to_users.sql"},
        new String[]{"16",   "create circles and reputation", "V16__create_circles_and_reputation.sql"},
        new String[]{"17",   "create fcm token table",        "V17__create_fcm_token_table.sql"},
        new String[]{"18",   "add last active at",            "V18__add_last_active_at.sql"},
        new String[]{"19",   "create circle broadcast",       "V19__create_circle_broadcast.sql"},
        new String[]{"20",   "add external link to huddle",   "V20__add_external_link_to_huddle.sql"},
        new String[]{"21",   "add entry fee to huddle",       "V21__add_entry_fee_to_huddle.sql"},
        new String[]{"22",   "create circle moments",         "V22__create_circle_moments.sql"},
        new String[]{"23",   "add photo url to huddle",       "V23__add_photo_url_to_huddle.sql"},
        new String[]{"24",   "create payments",               "V24__create_payments.sql"}
    );

    @Bean
    public FlywayMigrationStrategy flywayMigrationStrategy(DataSource dataSource) {
        return flyway -> {
            JdbcTemplate jdbc = new JdbcTemplate(dataSource);

            // 0. The backfill below claims V1..V24 are already applied. That is only true of
            //    the prod database, whose schema pre-dates Flyway. On an empty database the
            //    claim is a lie: the tables were never created, so Flyway skips straight to
            //    V25, which then fails on the missing `huddle` table. Detect a real
            //    pre-Flyway database by looking for a table V1 creates, rather than assuming.
            if (!tableExists(jdbc, "users") && !tableExists(jdbc, "flyway_schema_history")) {
                log.info("Empty database detected — running the full V1..V{} migration set",
                        LEGACY_MIGRATIONS.get(LEGACY_MIGRATIONS.size() - 1)[0]);
                flyway.migrate();
                return;
            }

            // 1. On a database that pre-dates Flyway, flyway_schema_history does not exist.
            //    baseline() creates it so the legacy-history backfill below has a table to
            //    write to, and so migrate() never tries to re-run the pre-existing schema.
            //    No-ops (throws, which we ignore) when the history table already exists.
            try {
                flyway.baseline();
                log.info("Flyway baseline created");
            } catch (Exception e) {
                log.info("Flyway baseline skipped (history table already present)");
            }

            // 2. Backfill any V1..V24 rows that aren't recorded yet (checksum=0 placeholder).
            ensureLegacyHistoryEntries(jdbc);
            fixNotificationTypeConstraint(jdbc);

            // 3. repair() realigns the placeholder/legacy checksums with the actual migration
            //    files and removes any failed-migration rows, so migrate()'s validation passes.
            try {
                flyway.repair();
                log.info("Flyway repair completed");
            } catch (Exception e) {
                log.warn("Flyway repair skipped: {}", e.getMessage());
            }

            // 4. Apply everything from V25 onward.
            flyway.migrate();
        };
    }

    /** True if {@code name} exists in the connection's current schema. */
    private boolean tableExists(JdbcTemplate jdbc, String name) {
        try {
            return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM information_schema.tables " +
                "WHERE table_schema = current_schema() AND table_name = ?)",
                Boolean.class, name));
        } catch (Exception e) {
            // Treat an unreadable catalog as "not empty" so we fall through to the
            // legacy path — the conservative choice for the existing prod database.
            log.warn("Could not check for table {}: {}", name, e.getMessage());
            return true;
        }
    }

    private void ensureLegacyHistoryEntries(JdbcTemplate jdbc) {
        for (String[] m : LEGACY_MIGRATIONS) {
            try {
                jdbc.update(
                    "INSERT INTO flyway_schema_history " +
                    "(installed_rank, version, description, type, script, checksum, installed_by, installed_on, execution_time, success) " +
                    "SELECT COALESCE(MAX(installed_rank), 0) + 1, ?, ?, 'SQL', ?, 0, 'system', NOW(), 0, true " +
                    "FROM flyway_schema_history " +
                    "WHERE NOT EXISTS (SELECT 1 FROM flyway_schema_history WHERE version = ?)",
                    m[0], m[1], m[2], m[0]
                );
            } catch (Exception e) {
                log.warn("Could not insert flyway history for V{}: {}", m[0], e.getMessage());
            }
        }
        log.info("Legacy Flyway history entries ensured");
    }

    /**
     * Rewrite the notification type check to match {@link
     * com.gullygram.backend.entity.Notification.NotificationType} exactly.
     *
     * <p>Derived from the enum rather than a hardcoded list on purpose. This runs
     * on every boot, before {@code migrate()}, so a literal list here silently
     * overwrites whatever V27/V28/V38/V49 established — and because those
     * migrations are already recorded as applied, they never re-run to restore
     * it. That is how every type added after V27 (CHILD_CHECKED_IN,
     * SKILL_LEVEL_UP, SESSION_REMINDER, HUDDLE_REMINDER_OWNER, MEMBERSHIP) came
     * to be rejected at insert, with NudgeService swallowing the failures so the
     * nudges just never arrived.
     */
    private void fixNotificationTypeConstraint(JdbcTemplate jdbc) {
        String allowed = java.util.Arrays
                .stream(com.gullygram.backend.entity.Notification.NotificationType.values())
                .map(t -> "'" + t.name() + "'")
                .collect(java.util.stream.Collectors.joining(","));
        try {
            jdbc.execute("ALTER TABLE notification DROP CONSTRAINT IF EXISTS notification_type_check");
            jdbc.execute(
                "ALTER TABLE notification ADD CONSTRAINT notification_type_check " +
                "CHECK (type IN (" + allowed + "))");
            log.info("notification_type_check constraint updated ({} types)",
                com.gullygram.backend.entity.Notification.NotificationType.values().length);
        } catch (Exception e) {
            log.warn("Could not update notification_type_check: {}", e.getMessage());
        }
    }
}
