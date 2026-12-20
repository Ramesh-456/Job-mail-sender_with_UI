package com.jobmail.service;

import com.jobmail.exception.FatalMailException;
import com.jobmail.exception.NonRetryableMailException;
import com.jobmail.model.AppSettings;
import com.jobmail.model.Recruiter;
import com.jobmail.util.HtmlUtils;
import jakarta.mail.MessagingException;
import jakarta.mail.SendFailedException;
import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.MimeMessage;
import org.springframework.core.io.FileSystemResource;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailParseException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;

/** Builds the HTML email with the resume attached and sends it through the configured SMTP server. */
@Service
public class MailService {

    private final JavaMailSender mailSender;
    private final AppSettings settings;

    public MailService(JavaMailSender mailSender, AppSettings settings) {
        this.mailSender = mailSender;
        this.settings = settings;
    }

    /**
     * @throws FatalMailException        SMTP login rejected - every further email would fail too
     * @throws NonRetryableMailException the message itself is bad (e.g. invalid recipient address)
     * @throws org.springframework.mail.MailException transient failure; the caller may retry
     */
    public void send(Recruiter recruiter, String subject, String htmlBody) {
        MimeMessage message = buildMessage(recruiter, subject, htmlBody);
        try {
            mailSender.send(message);
        } catch (MailAuthenticationException e) {
            throw new FatalMailException("SMTP authentication failed - check mail.username / mail.password "
                    + "(Gmail needs an App Password)", e);
        } catch (MailParseException e) {
            throw new NonRetryableMailException("Invalid message for " + recruiter.email(), e);
        } catch (org.springframework.mail.MailException e) {
            if (hasPermanentRecipientError(e)) {
                throw new NonRetryableMailException("Recipient rejected: " + recruiter.email(), e);
            }
            throw e;
        }
    }

    private MimeMessage buildMessage(Recruiter recruiter, String subject, String htmlBody) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
            if (settings.fromName().isBlank()) {
                helper.setFrom(settings.username());
            } else {
                helper.setFrom(settings.username(), settings.fromName());
            }
            helper.setTo(recruiter.email());
            helper.setSubject(subject);
            helper.setText(HtmlUtils.toPlainText(htmlBody), htmlBody);
            helper.addAttachment(settings.resumeFile().getFileName().toString(),
                    new FileSystemResource(settings.resumeFile()));
            return message;
        } catch (MessagingException | UnsupportedEncodingException e) {
            throw new NonRetryableMailException("Cannot build message for " + recruiter.email(), e);
        }
    }

    private static boolean hasPermanentRecipientError(Throwable error) {
        for (Throwable t = error; t != null; t = t.getCause() == t ? null : t.getCause()) {
            if (t instanceof AddressException) {
                return true;
            }
            if (t instanceof SendFailedException sfe && sfe.getInvalidAddresses() != null
                    && sfe.getInvalidAddresses().length > 0) {
                return true;
            }
        }
        return false;
    }
}
