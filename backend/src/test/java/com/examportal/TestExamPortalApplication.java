package com.examportal;

import java.nio.file.Path;

import org.springframework.boot.SpringApplication;

/**
 * Starts the application against an embedded PostgreSQL and Redis for local development:
 * {@code ./mvnw spring-boot:test-run}. Data is kept in {@code target/dev-postgres} until
 * {@code ./mvnw clean}.
 */
public class TestExamPortalApplication {

    public static void main(String[] args) {
        EmbeddedPostgresConfig.persistentDataDirectory = Path.of("target", "dev-postgres").toAbsolutePath();
        SpringApplication.from(ExamPortalApplication::main)
                .with(EmbeddedPostgresConfig.class, EmbeddedRedisConfig.class)
                .run(args);
    }
}
