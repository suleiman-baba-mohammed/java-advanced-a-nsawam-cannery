package com.nsawam.cannery.tally;

import com.nsawam.cannery.exception.TallyException;
import com.nsawam.cannery.record.RecordLocation;
import java.util.Objects;

/**
 * The same run was recorded in more than one place, for example because a shift log
 * was copied or sent twice. Counting it again would over-report that line's cases, so
 * the tally stops instead.
 */
public final class DuplicateRunException extends TallyException {

    private final String runId;
    private final RecordLocation firstSeen;
    private final RecordLocation seenAgain;

    public DuplicateRunException(String runId, RecordLocation firstSeen, RecordLocation seenAgain) {
        super("run " + Objects.requireNonNull(runId, "runId") + " appears twice: "
                + Objects.requireNonNull(firstSeen, "firstSeen") + " and "
                + Objects.requireNonNull(seenAgain, "seenAgain"));
        this.runId = runId;
        this.firstSeen = firstSeen;
        this.seenAgain = seenAgain;
    }

    public String runId() {
        return runId;
    }

    public RecordLocation firstSeen() {
        return firstSeen;
    }

    public RecordLocation seenAgain() {
        return seenAgain;
    }
}
