package com.jobmail.exception;

/** A failure that will affect every email (e.g. wrong SMTP credentials). The whole run is aborted. */
public class FatalMailException extends JobMailException {

    public FatalMailException(String message, Throwable cause) {
        super(message, cause);
    }
}
