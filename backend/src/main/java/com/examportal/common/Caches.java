package com.examportal.common;

import java.util.function.Supplier;

import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Read-through caching in Redis for data that is read far more often than it changes.
 * Evictions requested inside a transaction happen after it commits, so a concurrent reader
 * cannot put the old value back while the change is still uncommitted.
 */
@Component
public class Caches {

    public static final String COURSES = "courses";
    public static final String EXAMINATIONS = "examinations";
    public static final String SLOTS = "slots";
    public static final String RUBRICS = "rubrics";

    private final CacheManager cacheManager;

    public Caches(CacheManager cacheManager) {
        this.cacheManager = cacheManager;
    }

    /** Returns the cached value, loading and storing it on a miss. */
    @SuppressWarnings("unchecked")
    public <T> T get(String cacheName, Object key, Supplier<T> loader) {
        Cache cache = cache(cacheName);
        Cache.ValueWrapper cached = cache.get(key);
        if (cached != null) {
            return (T) cached.get();
        }
        T value = loader.get();
        cache.put(key, value);
        return value;
    }

    public void evict(String cacheName, Object key) {
        afterCommit(() -> cache(cacheName).evict(key));
    }

    public void clear(String... cacheNames) {
        afterCommit(() -> {
            for (String cacheName : cacheNames) {
                cache(cacheName).clear();
            }
        });
    }

    private Cache cache(String name) {
        Cache cache = cacheManager.getCache(name);
        if (cache == null) {
            throw new IllegalStateException("No cache named " + name);
        }
        return cache;
    }

    public static void afterCommit(Runnable action) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            action.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                action.run();
            }
        });
    }
}
