package com.jobmail.util;

import com.jobmail.exception.JobMailException;
import com.jobmail.exception.RetryExhaustedException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.function.Predicate;

/** Runs an action up to {@code maxAttempts} times, waiting {@code delay} between attempts. */
public final class RetryExecutor {

    private static final Logger log = LoggerFactory.getLogger(RetryExecutor.class);

    @FunctionalInterface
    public interface Action {
        void run() throws Exception;
    }

    private final int maxAttempts;
    private final Duration delay;

    public RetryExecutor(int maxAttempts, Duration delay) {
        if (maxAttempts < 1) {
            throw new IllegalArgumentException("maxAttempts must be >= 1");
        }
        this.maxAttempts = maxAttempts;
        this.delay = delay;
    }

    /**
     * @param retryable decides whether a failure is worth another attempt; non-retryable failures are
     *                  rethrown immediately
     * @throws RetryExhaustedException when every attempt failed
     */
    public void execute(String description, Action action, Predicate<Exception> retryable) {
        Exception last = null;
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                action.run();
                return;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new JobMailException("Interrupted while: " + description, e);
            } catch (Exception e) {
                if (!retryable.test(e)) {
                    throw e instanceof RuntimeException re ? re : new JobMailException(description, e);
                }
                last = e;
                log.warn("Attempt {}/{} failed ({}): {}", attempt, maxAttempts, description, summarize(e));
                if (attempt < maxAttempts) {
                    pause();
                }
            }
        }
        throw new RetryExhaustedException(
                "Gave up after " + maxAttempts + " attempts: " + description, last);
    }

    private void pause() {
        if (delay.isZero() || delay.isNegative()) {
            return;
        }
        log.info("Waiting {}s before retrying...", delay.toSeconds());
        try {
            Thread.sleep(delay.toMillis());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new JobMailException("Interrupted while waiting to retry", e);
        }
    }

    /** One-line "ExceptionType: message" of the root cause, safe for single-line log files. */
    public static String summarize(Throwable error) {
        Throwable root = error;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        String message = root.getMessage() == null ? "" : ": " + root.getMessage().replaceAll("\\s+", " ").trim();
        return root.getClass().getSimpleName() + message;
    }
}
