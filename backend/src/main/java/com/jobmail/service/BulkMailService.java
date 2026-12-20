package com.jobmail.service;

import com.jobmail.exception.BusyException;
import com.jobmail.exception.ConfigurationException;
import com.jobmail.exception.FatalMailException;
import com.jobmail.exception.JobMailException;
import com.jobmail.exception.NonRetryableMailException;
import com.jobmail.exception.RetryExhaustedException;
import com.jobmail.model.AppSettings;
import com.jobmail.model.BatchResult;
import com.jobmail.model.RecipientResult;
import com.jobmail.model.Recruiter;
import com.jobmail.model.ResultStatus;
import com.jobmail.model.RunSummary;
import com.jobmail.model.SendStatus;
import com.jobmail.util.HtmlUtils;
import com.jobmail.util.RetryExecutor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.locks.ReentrantLock;

/** Orchestrates a send: duplicate check -> render -> send (with retry) -> log, for a list of recruiters from the UI. */
@Service
public class BulkMailService {

    private static final Logger log = LoggerFactory.getLogger(BulkMailService.class);
    private static final int PREVIEW_CHARS = 400;

    private final ReentrantLock runLock = new ReentrantLock();
    private final AppSettings settings;
    private final TemplateService templates;
    private final MailService mailService;
    private final SentMailRegistry sentRegistry;
    private final MailLogService mailLog;

    public BulkMailService(AppSettings settings, TemplateService templates, MailService mailService,
                           SentMailRegistry sentRegistry, MailLogService mailLog) {
        this.settings = settings;
        this.templates = templates;
        this.mailService = mailService;
        this.sentRegistry = sentRegistry;
        this.mailLog = mailLog;
    }

    /**
     * @param dryRun when true nothing is sent or written; each email is only previewed
     * @throws BusyException when another send is still running
     */
    public BatchResult send(List<Recruiter> recruiters, boolean dryRun) {
        if (!runLock.tryLock()) {
            throw new BusyException("Another send is already in progress - wait for it to finish");
        }
        try {
            List<RecipientResult> results = new ArrayList<>();
            RunSummary summary = execute(recruiters, dryRun, results);
            return BatchResult.of(dryRun, summary, results);
        } finally {
            runLock.unlock();
        }
    }

    private RunSummary execute(List<Recruiter> recruiters, boolean dryRun, List<RecipientResult> results) {
        if (!dryRun) {
            settings.validateForSending();
        }
        if (!Files.isRegularFile(settings.resumeFile())) {
            throw new ConfigurationException("Resume not found: " + settings.resumeFile().toAbsolutePath());
        }
        templates.load();
        sentRegistry.load();

        RunSummary summary = new RunSummary();
        summary.setTotal(recruiters.size());
        log.info("{} recruiter(s) to process{}", recruiters.size(), dryRun ? " [DRY RUN - nothing will be sent]" : "");

        RetryExecutor retry = new RetryExecutor(settings.retryAttempts(), settings.retryDelay());
        for (int i = 0; i < recruiters.size(); i++) {
            Recruiter recruiter = recruiters.get(i);
            String progress = "[" + (i + 1) + "/" + recruiters.size() + "] ";
            boolean attempted = process(recruiter, progress, dryRun, retry, summary, results);
            if (summary.isAborted()) {
                for (Recruiter rest : recruiters.subList(i + 1, recruiters.size())) {
                    results.add(new RecipientResult(rest.email(), ResultStatus.NOT_ATTEMPTED,
                            "Run aborted before this recipient"));
                }
                break;
            }
            if (attempted && !dryRun && i < recruiters.size() - 1) {
                pauseBetweenMails();
            }
        }
        return summary;
    }

    /** @return true when an email was actually sent or attempted (used to decide on the inter-mail pause) */
    private boolean process(Recruiter recruiter, String progress, boolean dryRun,
                            RetryExecutor retry, RunSummary summary, List<RecipientResult> results) {
        String email = recruiter.email();

        if (sentRegistry.isAlreadySent(email)) {
            log.info("{}SKIPPED (already sent): {}", progress, email);
            summary.incrementSkipped();
            results.add(new RecipientResult(email, ResultStatus.SKIPPED, "Already sent earlier"));
            if (!dryRun) {
                mailLog.record(SendStatus.SKIPPED, email, "already sent");
            }
            return false;
        }

        String subject = templates.renderSubject(recruiter);
        String body = templates.renderBody(recruiter);

        if (dryRun) {
            preview(progress, recruiter, subject, body);
            summary.incrementPreviewed();
            results.add(new RecipientResult(email, ResultStatus.PREVIEW, "Subject: " + subject));
            return false;
        }

        log.info("{}Sending to {} ({}, {})", progress, email, recruiter.name(), recruiter.company());
        try {
            retry.execute("send to " + email,
                    () -> mailService.send(recruiter, subject, body),
                    e -> !(e instanceof JobMailException));
            sentRegistry.markSent(email);
            mailLog.record(SendStatus.SUCCESS, email, null);
            summary.incrementSent();
            results.add(new RecipientResult(email, ResultStatus.SENT, "Sent"));
            log.info("{}SUCCESS: {}", progress, email);
        } catch (FatalMailException e) {
            fail(email, RetryExecutor.summarize(e), summary);
            results.add(new RecipientResult(email, ResultStatus.FAILED, e.getMessage()));
            log.error("Aborting run: {}", e.getMessage());
            summary.markAborted();
        } catch (NonRetryableMailException e) {
            fail(email, e.getMessage() + " - " + RetryExecutor.summarize(e), summary);
            results.add(new RecipientResult(email, ResultStatus.FAILED, e.getMessage()));
            log.error("{}FAILED: {} ({})", progress, email, e.getMessage());
        } catch (RetryExhaustedException e) {
            fail(email, RetryExecutor.summarize(e), summary);
            results.add(new RecipientResult(email, ResultStatus.FAILED,
                    "Failed after " + settings.retryAttempts() + " attempts: " + RetryExecutor.summarize(e)));
            log.error("{}FAILED after {} attempts: {}", progress, settings.retryAttempts(), email);
        }
        return true;
    }

    private void fail(String email, String reason, RunSummary summary) {
        mailLog.record(SendStatus.FAILED, email, reason);
        summary.incrementFailed();
    }

    private void preview(String progress, Recruiter recruiter, String subject, String body) {
        String text = HtmlUtils.toPlainText(body);
        String excerpt = text.length() > PREVIEW_CHARS ? text.substring(0, PREVIEW_CHARS) + " ..." : text;
        log.info("{}DRY RUN -> To: {} | Subject: {} | Attachment: {}\n{}\n{}",
                progress, recruiter.email(), subject, settings.resumeFile().getFileName(),
                "-".repeat(60), excerpt);
    }

    private void pauseBetweenMails() {
        long millis = settings.delayBetweenMails().toMillis();
        if (millis <= 0) {
            return;
        }
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new JobMailException("Interrupted", e);
        }
    }
}
