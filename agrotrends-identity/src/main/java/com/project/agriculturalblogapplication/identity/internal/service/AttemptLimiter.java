package com.project.agriculturalblogapplication.identity.internal.service;

import com.project.agriculturalblogapplication.identity.api.ApplicationException;
import com.project.agriculturalblogapplication.identity.api.ErrorCode;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

@Component
public class AttemptLimiter {

    private static final int EVICTION_THRESHOLD = 10_000;

    private static final class Entry {
        int count;
        long windowStart;
        long windowMillis;
        int max;
    }

    private final ConcurrentHashMap<String, Entry> entries = new ConcurrentHashMap<>();
    private final LongSupplier clock;

    public AttemptLimiter() {
        this(System::currentTimeMillis);
    }

    AttemptLimiter(LongSupplier clock) {
        this.clock = clock;
    }

    public synchronized void check(String key, int max, Duration window, String lang) {
        if (isBlocked(key)) {
            throw new ApplicationException(HttpStatus.TOO_MANY_REQUESTS, ErrorCode.ERROR_TOO_MANY_ATTEMPTS, lang);
        }
        record(key, max, window);
    }

    public synchronized Runnable reserve(String key, int max, Duration window, String lang) {
        check(key, max, window, lang);
        Entry entry = entries.get(key);
        synchronized (entry) {
            long reservedWindow = entry.windowStart;
            return () -> {
                synchronized (entry) {
                    if (entry.windowStart == reservedWindow) {
                        entry.count--;
                    }
                }
            };
        }
    }

    public boolean isBlocked(String key) {
        Entry entry = entries.get(key);
        if (entry == null) {
            return false;
        }
        synchronized (entry) {
            return clock.getAsLong() - entry.windowStart < entry.windowMillis && entry.count >= entry.max;
        }
    }

    public void record(String key, int max, Duration window) {
        long now = clock.getAsLong();
        if (entries.size() > EVICTION_THRESHOLD) {
            evictExpired(now);
        }
        Entry entry = entries.computeIfAbsent(key, k -> new Entry());
        synchronized (entry) {
            if (entry.count == 0 || now - entry.windowStart >= entry.windowMillis) {
                entry.count = 0;
                entry.windowStart = now;
            }
            entry.count++;
            entry.max = max;
            entry.windowMillis = window.toMillis();
        }
    }

    public void reset(String key) {
        entries.remove(key);
    }

    private void evictExpired(long now) {
        entries.entrySet().removeIf(e -> {
            synchronized (e.getValue()) {
                return now - e.getValue().windowStart >= e.getValue().windowMillis;
            }
        });
    }
}
