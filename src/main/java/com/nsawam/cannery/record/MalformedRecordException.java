package com.nsawam.cannery.record;

import com.nsawam.cannery.exception.TallyException;
import java.util.Objects;

/** A shift log line that does not have the shape {@code line,runId,type,cases}. */
public final class MalformedRecordException extends TallyException {

    private final RecordLocation location;

    public MalformedRecordException(RecordLocation location, String problem) {
        super(Objects.requireNonNull(location, "location") + ": " + Objects.requireNonNull(problem, "problem"));
        this.location = location;
    }

    public RecordLocation location() {
        return location;
    }
}
