package com.jobmail.exception;

import java.util.List;

/** The submitted recruiter list is invalid; carries one entry per offending field. */
public class RequestValidationException extends JobMailException {

    public record FieldIssue(int index, String field, String message) {
    }

    private final List<FieldIssue> issues;

    public RequestValidationException(String message, List<FieldIssue> issues) {
        super(message);
        this.issues = List.copyOf(issues);
    }

    public List<FieldIssue> getIssues() {
        return issues;
    }
}
