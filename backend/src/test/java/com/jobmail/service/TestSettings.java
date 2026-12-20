package com.jobmail.service;

import com.jobmail.model.AppSettings;

import java.nio.file.Path;
import java.time.Duration;

final class TestSettings {

    private TestSettings() {
    }

    static AppSettings with(Path dir, Path template) {
        return new AppSettings("me@gmail.com", "secret", "smtp.gmail.com", 587, "Me",
                "Hello {{companyName}}",
                template, dir.resolve("resume.pdf"),
                dir.resolve("sent-mails.txt"), dir.resolve("logs/mail-log.txt"), dir.resolve("logs/failed.txt"),
                3, Duration.ZERO, Duration.ZERO);
    }
}
