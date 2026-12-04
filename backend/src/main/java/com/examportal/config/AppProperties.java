package com.examportal.config;

import java.time.Duration;
import java.time.ZoneId;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
public record AppProperties(ZoneId timezone, Cors cors, Admin admin, Mail mail, Cache cache, Export export) {

    public record Cors(List<String> allowedOrigins) {
    }

    public record Admin(String email, String password, String firstName, String lastName) {
    }

    public record Mail(String from) {
    }

    public record Cache(Duration timeToLive, Duration slotsTimeToLive) {
    }

    public record Export(Duration retention) {
    }
}
