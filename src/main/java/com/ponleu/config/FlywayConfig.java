package com.ponleu.config;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.stream.Stream;
import org.flywaydb.core.Flyway;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.flyway.autoconfigure.FlywayMigrationStrategy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class FlywayConfig {

    private static final Logger log = LoggerFactory.getLogger(FlywayConfig.class);

    @Bean
    FlywayMigrationStrategy migrationStrategy(MigrationProperties migration, StorageProperties storage) {
        return flyway -> {
            if (migration.fresh()) {
                log.warn("DB_MIGRATE_FRESH is on: dropping every table and stored image, then migrating from V1. Set it back to false.");
                Flyway.configure().configuration(flyway.getConfiguration()).cleanDisabled(false).load().clean();
                deleteStoredFiles(Path.of(storage.path()));
            }
            flyway.migrate();
        };
    }

    private static void deleteStoredFiles(Path storage) {
        for (String folder : new String[]{"images", "failed-records"}) {
            Path directory = storage.resolve(folder);
            if (!Files.isDirectory(directory)) {
                continue;
            }
            try (Stream<Path> files = Files.walk(directory)) {
                for (Path file : files.sorted(Comparator.reverseOrder()).filter(path -> !path.equals(directory)).toList()) {
                    Files.delete(file);
                }
            } catch (IOException exception) {
                throw new UncheckedIOException("Could not empty " + directory, exception);
            }
        }
    }
}
