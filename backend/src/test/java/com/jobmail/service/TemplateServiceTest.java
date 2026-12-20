package com.jobmail.service;

import com.jobmail.exception.ConfigurationException;
import com.jobmail.model.Recruiter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TemplateServiceTest {

    @TempDir
    Path dir;

    @Test
    void replacesPlaceholdersAndEscapesHtml() throws Exception {
        TemplateService service = serviceFor("<p>Hi {{recruiterName}}, {{ companyName }}!</p>");
        String body = service.renderBody(new Recruiter("Ashish <b>", "A&B", "a@b.com"));
        assertEquals("<p>Hi Ashish &lt;b&gt;, A&amp;B!</p>", body);
    }

    @Test
    void rejectsUnknownPlaceholders() throws Exception {
        TemplateService service = serviceFor("<p>{{recruitername}} {{salary}}</p>");
        assertThrows(ConfigurationException.class, service::load);
    }

    private TemplateService serviceFor(String html) throws Exception {
        Path template = dir.resolve("t.html");
        Files.writeString(template, html);
        return new TemplateService(TestSettings.with(dir, template));
    }
}
