package com.examportal.config;

import org.springframework.boot.autoconfigure.cache.RedisCacheManagerBuilderCustomizer;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

import com.examportal.common.Caches;

@Configuration
@EnableScheduling
@EnableAsync
@EnableCaching
public class SchedulingConfig {

    /** Every cache entry expires; slot lists sooner than the rest. */
    @Bean
    RedisCacheManagerBuilderCustomizer cacheExpiry(AppProperties properties) {
        RedisCacheConfiguration base = RedisCacheConfiguration.defaultCacheConfig()
                .prefixCacheNameWith("exam:cache:")
                .entryTtl(properties.cache().timeToLive());
        return builder -> builder
                .cacheDefaults(base)
                .withCacheConfiguration(Caches.SLOTS, base.entryTtl(properties.cache().slotsTimeToLive()));
    }
}
