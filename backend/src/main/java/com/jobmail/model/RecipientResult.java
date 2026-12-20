package com.jobmail.model;

/** Outcome for one recipient of a batch. */
public record RecipientResult(String email, ResultStatus status, String message) {
}
