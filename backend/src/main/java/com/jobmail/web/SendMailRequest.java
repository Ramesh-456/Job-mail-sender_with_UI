package com.jobmail.web;

import java.util.List;

/** Body of POST /api/mails/send. */
public record SendMailRequest(List<RecruiterInput> recruiters, Boolean dryRun) {

    public record RecruiterInput(String name, String company, String email) {
    }

    public boolean isDryRun() {
        return Boolean.TRUE.equals(dryRun);
    }
}
