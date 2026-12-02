package com.nsawam.cannery.tally;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.nsawam.cannery.record.RecordLocation;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class DuplicateRunExceptionTest {

    @Test
    void namesTheRunAndBothPlacesItWasRecorded() {
        DuplicateRunException error = new DuplicateRunException("LINE_A-S1-1",
                new RecordLocation(Path.of("data", "LINE_A_shift01.log"), 1),
                new RecordLocation(Path.of("data", "LINE_A_shift01_copy.log"), 1));

        assertEquals("run LINE_A-S1-1 appears twice: LINE_A_shift01.log line 1 and LINE_A_shift01_copy.log line 1",
                error.getMessage());
    }

    @Test
    void namesAMissingLocation() {
        RecordLocation firstSeen = new RecordLocation(Path.of("LINE_A_shift01.log"), 1);

        NullPointerException error = assertThrows(NullPointerException.class,
                () -> new DuplicateRunException("LINE_A-S1-1", firstSeen, null));

        assertEquals("seenAgain", error.getMessage());
    }
}
