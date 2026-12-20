package com.jobmail.model;

/** Counters for one run. */
public class RunSummary {

    private int total;
    private int sent;
    private int failed;
    private int skipped;
    private int previewed;
    private boolean aborted;

    public void setTotal(int total) {
        this.total = total;
    }

    public void incrementSent() {
        sent++;
    }

    public void incrementFailed() {
        failed++;
    }

    public void incrementSkipped() {
        skipped++;
    }

    public void incrementPreviewed() {
        previewed++;
    }

    public void markAborted() {
        aborted = true;
    }

    public int getTotal() {
        return total;
    }

    public int getSent() {
        return sent;
    }

    public int getFailed() {
        return failed;
    }

    public int getSkipped() {
        return skipped;
    }

    public int getPreviewed() {
        return previewed;
    }

    public boolean isAborted() {
        return aborted;
    }

    public boolean isSuccessful() {
        return failed == 0 && !aborted;
    }
}
