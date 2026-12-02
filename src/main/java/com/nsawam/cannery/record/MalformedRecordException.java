package com.nsawam.cannery.record;

import com.nsawam.cannery.exception.TallyException;

/** A shift log line that does not have the shape {@code line,runId,type,cases}. */
public class MalformedRecordException extends TallyException {

    private final RecordLocation location;

    public MalformedRecordException(RecordLocation location, String problem) {
        super(location + ": " + problem);
        this.location = location;
    }

    public RecordLocation location() {
        return location;
    }
}
