package com.jobmail.exception;

/** Another run is already in progress; runs are serialised so the sent-mails registry stays consistent. */
public class BusyException extends JobMailException {

    public BusyException(String message) {
        super(message);
    }
}
