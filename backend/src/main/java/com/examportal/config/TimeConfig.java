package com.examportal.config;

import java.time.Clock;
import java.util.TimeZone;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The portal stores wall-clock times without a zone (booking windows, slot times), so the whole
 * application runs in one configured zone rather than whatever the host happens to use.
 */
@Configuration
public class TimeConfig {

    public TimeConfig(AppProperties properties) {
        TimeZone.setDefault(TimeZone.getTimeZone(properties.timezone()));
    }

    @Bean
    public Clock clock(AppProperties properties) {
        return Clock.system(properties.timezone());
    }
}
