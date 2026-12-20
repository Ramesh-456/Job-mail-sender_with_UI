package com.jobmail.service;

import com.jobmail.exception.ConfigurationException;
import com.jobmail.model.AppSettings;
import com.jobmail.model.Recruiter;
import com.jobmail.util.HtmlUtils;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Loads email-template.html and replaces {{recruiterName}} / {{companyName}}. */
@Service
public class TemplateService {

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{\\{\\s*(\\w+)\\s*}}");

    private final Path templateFile;
    private final String subjectTemplate;
    private String template;

    public TemplateService(AppSettings settings) {
        this.templateFile = settings.templateFile();
        this.subjectTemplate = settings.subject();
    }

    /** Reads the template and rejects unknown placeholders (typos) before anything is sent. */
    public void load() {
        if (!Files.isRegularFile(templateFile)) {
            throw new ConfigurationException("Template file not found: " + templateFile.toAbsolutePath());
        }
        try {
            template = Files.readString(templateFile, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new ConfigurationException("Cannot read template: " + templateFile.toAbsolutePath(), e);
        }
        checkPlaceholders(template, templateFile.toString());
        checkPlaceholders(subjectTemplate, "mail.subject");
    }

    public String renderBody(Recruiter recruiter) {
        return replace(requireLoaded(), values(recruiter), true);
    }

    public String renderSubject(Recruiter recruiter) {
        return replace(subjectTemplate, values(recruiter), false);
    }

    private String requireLoaded() {
        if (template == null) {
            load();
        }
        return template;
    }

    private static Map<String, String> values(Recruiter recruiter) {
        return Map.of(
                "recruitername", orDefault(recruiter.name(), "there"),
                "companyname", orDefault(recruiter.company(), "your company"));
    }

    private static String orDefault(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    private static void checkPlaceholders(String text, String source) {
        Matcher matcher = PLACEHOLDER.matcher(text);
        while (matcher.find()) {
            String key = matcher.group(1).toLowerCase();
            if (!key.equals("recruitername") && !key.equals("companyname")) {
                throw new ConfigurationException("Unknown placeholder {{" + matcher.group(1) + "}} in " + source
                        + " (supported: {{recruiterName}}, {{companyName}})");
            }
        }
    }

    private static String replace(String text, Map<String, String> values, boolean escapeHtml) {
        Matcher matcher = PLACEHOLDER.matcher(text);
        StringBuilder result = new StringBuilder();
        while (matcher.find()) {
            String value = values.get(matcher.group(1).toLowerCase());
            if (value == null) {
                value = matcher.group();
            } else if (escapeHtml) {
                value = HtmlUtils.escape(value);
            }
            matcher.appendReplacement(result, Matcher.quoteReplacement(value));
        }
        matcher.appendTail(result);
        return result.toString();
    }
}
