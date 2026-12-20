package com.jobmail.exception;

/** Missing/invalid configuration, template or attachment. The send cannot start. */
public class ConfigurationException extends JobMailException {

    public ConfigurationException(String message) {
        super(message);
    }

    public ConfigurationException(String message, Throwable cause) {
        super(message, cause);
    }
}
