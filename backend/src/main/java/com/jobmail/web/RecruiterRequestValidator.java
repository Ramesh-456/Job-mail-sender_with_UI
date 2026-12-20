package com.jobmail.web;

import com.jobmail.exception.RequestValidationException;
import com.jobmail.exception.RequestValidationException.FieldIssue;
import com.jobmail.model.Recruiter;
import com.jobmail.util.EmailValidator;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/** Validates and normalises the recruiter list coming from the UI. Collects every problem, not just the first. */
final class RecruiterRequestValidator {

    static final int MAX_RECIPIENTS = 100;
    private static final int MAX_TEXT = 100;
    private static final int MAX_EMAIL = 254;
    private static final Pattern CONTROL_CHARS = Pattern.compile("\\p{Cntrl}");

    private RecruiterRequestValidator() {
    }

    static List<Recruiter> validate(SendMailRequest request) {
        if (request == null || request.recruiters() == null || request.recruiters().isEmpty()) {
            throw new RequestValidationException("Add at least one recruiter before sending", List.of());
        }
        if (request.recruiters().size() > MAX_RECIPIENTS) {
            throw new RequestValidationException(
                    "Too many recipients (" + request.recruiters().size() + "); the limit is " + MAX_RECIPIENTS
                            + " per request", List.of());
        }

        List<FieldIssue> issues = new ArrayList<>();
        List<Recruiter> result = new ArrayList<>();
        Map<String, Integer> firstSeen = new HashMap<>();

        for (int i = 0; i < request.recruiters().size(); i++) {
            SendMailRequest.RecruiterInput input = request.recruiters().get(i);
            if (input == null) {
                issues.add(new FieldIssue(i, "email", "Row is empty"));
                continue;
            }
            String name = clean(input.name());
            String company = clean(input.company());
            String email = clean(input.email()).toLowerCase(Locale.ROOT);

            checkText(issues, i, "name", name);
            checkText(issues, i, "company", company);
            if (email.isEmpty()) {
                issues.add(new FieldIssue(i, "email", "Email is required"));
            } else if (email.length() > MAX_EMAIL || !EmailValidator.isValid(email)) {
                issues.add(new FieldIssue(i, "email", "'" + shorten(email) + "' is not a valid email address"));
            } else if (firstSeen.putIfAbsent(email, i) != null) {
                issues.add(new FieldIssue(i, "email", "Duplicate of row " + (firstSeen.get(email) + 1)));
            }
            result.add(new Recruiter(name, company, email));
        }

        if (!issues.isEmpty()) {
            throw new RequestValidationException(issues.size() + " problem(s) found in the recruiter list", issues);
        }
        return result;
    }

    private static void checkText(List<FieldIssue> issues, int index, String field, String value) {
        if (value.length() > MAX_TEXT) {
            issues.add(new FieldIssue(index, field, "Must be at most " + MAX_TEXT + " characters"));
        } else if (CONTROL_CHARS.matcher(value).find()) {
            issues.add(new FieldIssue(index, field, "Contains invalid characters"));
        }
    }

    private static String clean(String value) {
        return value == null ? "" : value.trim();
    }

    private static String shorten(String value) {
        return value.length() > 40 ? value.substring(0, 40) + "..." : value;
    }
}
