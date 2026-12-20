package com.jobmail.model;

public enum ResultStatus {
    SENT,
    FAILED,
    SKIPPED,
    PREVIEW,
    /** The run was aborted (e.g. SMTP login rejected) before this recipient was tried. */
    NOT_ATTEMPTED
}
