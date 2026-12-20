package com.jobmail.model;

/** One recruiter submitted from the UI. {@code email} is already trimmed and lower-cased. */
public record Recruiter(String name, String company, String email) {
}
