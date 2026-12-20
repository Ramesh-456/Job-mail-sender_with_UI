package com.jobmail.service;

import com.jobmail.exception.JobMailException;
import com.jobmail.model.AppSettings;
import com.jobmail.model.SendStatus;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** Appends results to logs/mail-log.txt ("STATUS | email") and failures to logs/failed-mails.txt. */
@Service
public class MailLogService {

    private static final DateTimeFormatter TIMESTAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final Path logFile;
    private final Path failedFile;

    public MailLogService(AppSettings settings) {
        this.logFile = settings.logFile();
        this.failedFile = settings.failedFile();
    }

    public synchronized void record(SendStatus status, String email, String detail) {
        String line = status + " | " + email + (status == SendStatus.SUCCESS || detail == null || detail.isBlank()
                ? "" : " | " + detail);
        append(logFile, line);
        if (status == SendStatus.FAILED) {
            append(failedFile, TIMESTAMP.format(LocalDateTime.now()) + " | " + email + " | " + detail);
        }
    }

    private void append(Path file, String line) {
        try {
            Path parent = file.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Files.writeString(file, line + System.lineSeparator(), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            throw new JobMailException("Cannot write to log file " + file.toAbsolutePath(), e);
        }
    }
}
