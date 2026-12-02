package com.nsawam.cannery.record;

import com.nsawam.cannery.exception.TallyException;

/**
 * A shift log line with a run type the program has not been taught to count, such as a
 * new kind of run added at the plant before the code was updated.
 */
public class UnknownRunTypeException extends TallyException {

    private final RecordLocation location;
    private final String runType;

    public UnknownRunTypeException(RecordLocation location, String runType) {
        super(location + ": unknown run type \"" + runType + "\"");
        this.location = location;
        this.runType = runType;
    }

    public RecordLocation location() {
        return location;
    }

    public String runType() {
        return runType;
    }
}
