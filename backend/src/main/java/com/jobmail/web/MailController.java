package com.jobmail.web;

import com.jobmail.model.AppSettings;
import com.jobmail.model.BatchResult;
import com.jobmail.service.BulkMailService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.file.Files;

/** REST API used by the Angular UI. */
@RestController
@RequestMapping("/api/mails")
public class MailController {

    private final BulkMailService bulkMailService;
    private final AppSettings settings;

    public MailController(BulkMailService bulkMailService, AppSettings settings) {
        this.bulkMailService = bulkMailService;
        this.settings = settings;
    }

    public record InfoResponse(String from, String subject, String resumeFile, boolean resumeFound,
                               int maxRecipients) {
    }

    @GetMapping("/info")
    public InfoResponse info() {
        return new InfoResponse(settings.username(), settings.subject(),
                settings.resumeFile().getFileName().toString(), Files.isRegularFile(settings.resumeFile()),
                RecruiterRequestValidator.MAX_RECIPIENTS);
    }

    @PostMapping("/send")
    public BatchResult send(@RequestBody SendMailRequest request) {
        return bulkMailService.send(RecruiterRequestValidator.validate(request), request.isDryRun());
    }
}
