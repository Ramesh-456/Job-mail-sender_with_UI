package com.jobmail.exception;

/** All retry attempts were used up. */
public class RetryExhaustedException extends JobMailException {

    public RetryExhaustedException(String message, Throwable cause) {
        super(message, cause);
    }
}
