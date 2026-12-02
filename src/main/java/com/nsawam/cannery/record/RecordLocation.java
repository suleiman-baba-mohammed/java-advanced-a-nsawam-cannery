package com.nsawam.cannery.record;

import java.nio.file.Path;
import java.util.Objects;

/** Where a record came from: the shift log and the line number within it (from 1). */
public record RecordLocation(Path file, int lineNumber) {

    public RecordLocation {
        Objects.requireNonNull(file, "file");
        if (lineNumber < 1) {
            throw new IllegalArgumentException("lineNumber starts at 1 but was " + lineNumber);
        }
    }

    @Override
    public String toString() {
        return file.getFileName() + " line " + lineNumber;
    }
}
