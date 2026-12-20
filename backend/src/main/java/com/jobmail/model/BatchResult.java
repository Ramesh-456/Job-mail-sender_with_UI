package com.jobmail.model;

import java.util.List;

/** Result of a batch sent through the web API. */
public record BatchResult(
        boolean dryRun,
        int total,
        int sent,
        int failed,
        int skipped,
        int previewed,
        boolean aborted,
        List<RecipientResult> results) {

    public static BatchResult of(boolean dryRun, RunSummary summary, List<RecipientResult> results) {
        return new BatchResult(dryRun, summary.getTotal(), summary.getSent(), summary.getFailed(),
                summary.getSkipped(), summary.getPreviewed(), summary.isAborted(), List.copyOf(results));
    }
}
