package com.examportal;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;

import javax.sql.DataSource;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

import com.zaxxer.hikari.HikariDataSource;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;

/**
 * Runs a real PostgreSQL server from downloaded binaries, so tests and the local dev runner need
 * neither Docker nor an installed database. One server is shared by every Spring context in the JVM.
 */
@TestConfiguration(proxyBeanMethods = false)
public class EmbeddedPostgresConfig {

    /** When set before the first context starts, data is kept in this directory across runs. */
    static Path persistentDataDirectory;

    private static EmbeddedPostgres postgres;

    private static synchronized EmbeddedPostgres postgres() {
        if (postgres == null) {
            try {
                EmbeddedPostgres.Builder builder = EmbeddedPostgres.builder();
                if (persistentDataDirectory != null) {
                    builder.setDataDirectory(persistentDataDirectory).setCleanDataDirectory(false);
                }
                postgres = builder.start();
            } catch (IOException ex) {
                throw new UncheckedIOException("Could not start embedded PostgreSQL", ex);
            }
        }
        return postgres;
    }

    @Bean
    DataSource dataSource() {
        HikariDataSource dataSource = new HikariDataSource();
        dataSource.setJdbcUrl(postgres().getJdbcUrl("postgres", "postgres"));
        dataSource.setMaximumPoolSize(20);
        return dataSource;
    }
}
