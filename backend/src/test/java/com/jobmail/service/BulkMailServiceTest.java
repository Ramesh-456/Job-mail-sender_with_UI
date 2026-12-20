package com.jobmail.service;

import com.jobmail.exception.BusyException;
import com.jobmail.exception.FatalMailException;
import com.jobmail.model.AppSettings;
import com.jobmail.model.BatchResult;
import com.jobmail.model.RecipientResult;
import com.jobmail.model.Recruiter;
import com.jobmail.model.ResultStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mail.MailSendException;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

class BulkMailServiceTest {

    private static final Recruiter ASHISH = new Recruiter("Ashish", "TCS", "ashish@tcs.com");
    private static final Recruiter PRIYA = new Recruiter("Priya", "Infosys", "priya@infosys.com");

    @TempDir
    Path dir;

    private MailService mailService;
    private AppSettings settings;
    private BulkMailService service;

    @BeforeEach
    void setUp() throws Exception {
        Path template = dir.resolve("email-template.html");
        Files.writeString(template, "<p>Hi {{recruiterName}} at {{companyName}}</p>");
        Files.writeString(dir.resolve("resume.pdf"), "pdf");
        Files.writeString(dir.resolve("sent-mails.txt"), "ASHISH@tcs.com\n");

        settings = TestSettings.with(dir, template);
        mailService = mock(MailService.class);
        service = new BulkMailService(settings, new TemplateService(settings),
                mailService, new SentMailRegistry(settings), new MailLogService(settings));
    }

    @Test
    void skipsDuplicatesAndLogsSuccess() throws Exception {
        BatchResult result = service.send(List.of(ASHISH, PRIYA), false);

        assertEquals(1, result.sent());
        assertEquals(1, result.skipped());
        verify(mailService, never()).send(argThat(r -> r.email().equals("ashish@tcs.com")), any(), any());
        verify(mailService, times(1)).send(argThat(r -> r.email().equals("priya@infosys.com")), any(), any());
        assertTrue(Files.readString(settings.logFile()).contains("SUCCESS | priya@infosys.com"));
        assertTrue(Files.readString(settings.sentFile()).contains("priya@infosys.com"));
    }

    @Test
    void retriesThreeTimesThenLogsFailureAndDoesNotMarkAsSent() throws Exception {
        doThrow(new MailSendException("smtp down")).when(mailService).send(any(), any(), any());

        BatchResult result = service.send(List.of(PRIYA), false);

        assertEquals(1, result.failed());
        verify(mailService, times(3)).send(any(), any(), any());
        assertTrue(Files.readString(settings.logFile()).contains("FAILED | priya@infosys.com"));
        assertFalse(Files.readString(settings.sentFile()).contains("priya@infosys.com"));
    }

    @Test
    void reportsPerRecipientResults() throws Exception {
        doThrow(new MailSendException("smtp down")).when(mailService)
                .send(argThat(r -> r.email().equals("bad@x.com")), any(), any());

        BatchResult result = service.send(List.of(
                ASHISH,
                new Recruiter("Bad", "X", "bad@x.com"),
                new Recruiter("New", "Y", "new@y.com")), false);

        assertEquals(List.of(ResultStatus.SKIPPED, ResultStatus.FAILED, ResultStatus.SENT),
                result.results().stream().map(RecipientResult::status).toList());
    }

    @Test
    void abortsOnAuthenticationFailureAndMarksRemainingNotAttempted() throws Exception {
        doThrow(new FatalMailException("auth failed", null)).when(mailService).send(any(), any(), any());

        BatchResult result = service.send(List.of(
                new Recruiter("A", "X", "a@x.com"), new Recruiter("B", "Y", "b@y.com")), false);

        assertTrue(result.aborted());
        verify(mailService, times(1)).send(any(), any(), any());
        assertEquals(List.of(ResultStatus.FAILED, ResultStatus.NOT_ATTEMPTED),
                result.results().stream().map(RecipientResult::status).toList());
    }

    @Test
    void rejectsConcurrentSend() throws Exception {
        CountDownLatch inSend = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        doAnswer(inv -> {
            inSend.countDown();
            release.await(5, TimeUnit.SECONDS);
            return null;
        }).when(mailService).send(any(), any(), any());

        Thread first = new Thread(() -> service.send(List.of(new Recruiter("A", "X", "a@x.com")), false));
        first.start();
        assertTrue(inSend.await(5, TimeUnit.SECONDS));
        try {
            assertThrows(BusyException.class,
                    () -> service.send(List.of(new Recruiter("B", "Y", "b@y.com")), false));
        } finally {
            release.countDown();
            first.join();
        }
    }

    @Test
    void dryRunSendsAndWritesNothing() throws Exception {
        BatchResult result = service.send(List.of(ASHISH, PRIYA), true);

        assertEquals(1, result.previewed());
        verify(mailService, never()).send(any(), any(), any());
        assertFalse(Files.exists(settings.logFile()));
        assertEquals("ASHISH@tcs.com\n", Files.readString(settings.sentFile()));
    }
}
