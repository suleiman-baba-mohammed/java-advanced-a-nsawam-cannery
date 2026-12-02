package com.nsawam.cannery.exception;

import java.time.Duration;
import java.util.Objects;

/**
 * The workers did not finish counting every log within the time limit, so the totals
 * would be incomplete. The unfinished workers have been told to stop.
 */
public final class TallyTimeoutException extends TallyException {

    private final Duration timeLimit;
    private final long unfinishedLogs;

    public TallyTimeoutException(Duration timeLimit, long unfinishedLogs, long totalLogs) {
        super("counting did not finish within " + describe(Objects.requireNonNull(timeLimit, "timeLimit")) + "; "
                + unfinishedLogs + " of " + totalLogs + " logs were still being counted");
        this.timeLimit = timeLimit;
        this.unfinishedLogs = unfinishedLogs;
    }

    public Duration timeLimit() {
        return timeLimit;
    }

    public long unfinishedLogs() {
        return unfinishedLogs;
    }

    private static String describe(Duration duration) {
        return duration.toSeconds() > 0 ? duration.toSeconds() + " s" : duration.toMillis() + " ms";
    }
}
