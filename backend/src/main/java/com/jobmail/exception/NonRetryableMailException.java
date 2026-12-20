package com.jobmail.exception;

/** A failure that retrying cannot fix for this recipient (e.g. malformed address). */
public class NonRetryableMailException extends JobMailException {

    public NonRetryableMailException(String message, Throwable cause) {
        super(message, cause);
    }
}
