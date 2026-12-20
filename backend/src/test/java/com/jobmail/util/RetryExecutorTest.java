package com.jobmail.util;

import com.jobmail.exception.NonRetryableMailException;
import com.jobmail.exception.RetryExhaustedException;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RetryExecutorTest {

    private final RetryExecutor retry = new RetryExecutor(3, Duration.ZERO);

    @Test
    void succeedsAfterTransientFailures() {
        AtomicInteger calls = new AtomicInteger();
        retry.execute("task", () -> {
            if (calls.incrementAndGet() < 3) {
                throw new IllegalStateException("temporary");
            }
        }, e -> true);
        assertEquals(3, calls.get());
    }

    @Test
    void givesUpAfterMaxAttempts() {
        AtomicInteger calls = new AtomicInteger();
        assertThrows(RetryExhaustedException.class, () -> retry.execute("task", () -> {
            calls.incrementAndGet();
            throw new IllegalStateException("down");
        }, e -> true));
        assertEquals(3, calls.get());
    }

    @Test
    void doesNotRetryNonRetryableFailures() {
        AtomicInteger calls = new AtomicInteger();
        assertThrows(NonRetryableMailException.class, () -> retry.execute("task", () -> {
            calls.incrementAndGet();
            throw new NonRetryableMailException("bad address", null);
        }, e -> !(e instanceof NonRetryableMailException)));
        assertEquals(1, calls.get());
    }
}
