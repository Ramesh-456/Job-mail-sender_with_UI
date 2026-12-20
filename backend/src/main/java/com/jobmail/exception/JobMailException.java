package com.jobmail.exception;

/** Base type for all application-level failures. */
public class JobMailException extends RuntimeException {

    public JobMailException(String message) {
        super(message);
    }

    public JobMailException(String message, Throwable cause) {
        super(message, cause);
    }
}
