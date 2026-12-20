package com.jobmail.model;

import com.jobmail.exception.ConfigurationException;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.nio.file.Path;
import java.time.Duration;

/** Immutable application configuration, bound from the {@code jobmail.*} keys in application.properties. */
@ConfigurationProperties(prefix = "jobmail")
public record AppSettings(
        String username,
        String password,
        @DefaultValue("smtp.gmail.com") String host,
        @DefaultValue("587") int port,
        @DefaultValue("") String fromName,
        @DefaultValue("Application for Java Full Stack Developer Position") String subject,
        @DefaultValue("email-template.html") Path templateFile,
        @DefaultValue("resume.pdf") Path resumeFile,
        @DefaultValue("sent-mails.txt") Path sentFile,
        @DefaultValue("logs/mail-log.txt") Path logFile,
        @DefaultValue("logs/failed-mails.txt") Path failedFile,
        @DefaultValue("3") int retryAttempts,
        @DefaultValue("10s") Duration retryDelay,
        @DefaultValue("3s") Duration delayBetweenMails) {

    private static final String PLACEHOLDER_USERNAME = "yourmail@gmail.com";
    private static final String PLACEHOLDER_PASSWORD = "YOUR_APP_PASSWORD";

    public AppSettings {
        if (retryAttempts < 1) {
            throw new ConfigurationException("jobmail.retry-attempts must be >= 1");
        }
        if (retryDelay.isNegative() || delayBetweenMails.isNegative()) {
            throw new ConfigurationException("jobmail delays must not be negative");
        }
    }

    /** Fails fast when SMTP details are missing or still contain the sample placeholders. */
    public void validateForSending() {
        if (isBlank(username) || !username.contains("@") || PLACEHOLDER_USERNAME.equalsIgnoreCase(username)) {
            throw new ConfigurationException("application.properties: set a real 'jobmail.username'");
        }
        if (isBlank(password) || PLACEHOLDER_PASSWORD.equals(password)) {
            throw new ConfigurationException("application.properties: set 'jobmail.password' (use an App Password)");
        }
        if (isBlank(host)) {
            throw new ConfigurationException("application.properties: set 'jobmail.host'");
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    /** Never prints the password. */
    @Override
    public String toString() {
        return "AppSettings[username=" + username + ", host=" + host + ", port=" + port + "]";
    }
}
