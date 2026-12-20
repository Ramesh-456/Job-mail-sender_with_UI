package com.jobmail.service;

import com.jobmail.exception.ConfigurationException;
import com.jobmail.exception.JobMailException;
import com.jobmail.model.AppSettings;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Duplicate prevention backed by sent-mails.txt (one lower-cased email per line). */
@Service
public class SentMailRegistry {

    private static final Logger log = LoggerFactory.getLogger(SentMailRegistry.class);

    private final Path file;
    private final Set<String> sent = new HashSet<>();

    public SentMailRegistry(AppSettings settings) {
        this.file = settings.sentFile();
    }

    /** Reads the file; a missing file simply means nothing was sent yet. */
    public void load() {
        sent.clear();
        if (!Files.exists(file)) {
            return;
        }
        try {
            List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
            for (String line : lines) {
                String email = line.trim().toLowerCase(Locale.ROOT);
                if (!email.isEmpty() && !email.startsWith("#")) {
                    sent.add(email);
                }
            }
        } catch (IOException e) {
            throw new ConfigurationException("Cannot read " + file.toAbsolutePath(), e);
        }
        log.info("Loaded {} previously sent address(es) from {}", sent.size(), file);
    }

    public boolean isAlreadySent(String email) {
        return sent.contains(email.toLowerCase(Locale.ROOT));
    }

    /** Persists immediately so a crash mid-run never causes a second email to the same recruiter. */
    public void markSent(String email) {
        String normalized = email.toLowerCase(Locale.ROOT);
        if (!sent.add(normalized)) {
            return;
        }
        try {
            Path parent = file.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Files.writeString(file, normalized + System.lineSeparator(), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            throw new JobMailException("Could not record " + normalized + " in " + file
                    + "; stopping to avoid duplicate emails", e);
        }
    }
}
