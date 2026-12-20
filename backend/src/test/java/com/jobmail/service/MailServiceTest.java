package com.jobmail.service;

import com.jobmail.model.AppSettings;
import com.jobmail.model.Recruiter;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mail.javamail.JavaMailSenderImpl;

import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MailServiceTest {

    @TempDir
    Path dir;

    @Test
    void buildsHtmlMessageWithResumeAttachment() throws Exception {
        Files.writeString(dir.resolve("resume.pdf"), "pdf-bytes");
        AppSettings settings = TestSettings.with(dir, dir.resolve("t.html"));

        AtomicReference<MimeMessage> captured = new AtomicReference<>();
        JavaMailSenderImpl sender = new JavaMailSenderImpl() {
            @Override
            public void send(MimeMessage message) {
                captured.set(message);
            }
        };

        new MailService(sender, settings)
                .send(new Recruiter("Ashish", "TCS", "ashish@tcs.com"), "Hello", "<p>Hi Ashish</p>");

        MimeMessage message = captured.get();
        message.saveChanges();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        message.writeTo(out);
        String raw = out.toString();

        assertEquals("ashish@tcs.com", message.getAllRecipients()[0].toString());
        assertEquals("Hello", message.getSubject());
        assertTrue(raw.contains("text/html"));
        assertTrue(raw.contains("filename=resume.pdf"));
    }
}
