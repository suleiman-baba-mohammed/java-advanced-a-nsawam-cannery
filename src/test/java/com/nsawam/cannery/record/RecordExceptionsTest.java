package com.nsawam.cannery.record;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class RecordExceptionsTest {

    private static final RecordLocation LINE_61 = new RecordLocation(Path.of("data", "LINE_A_shift01.log"), 61);

    @Test
    void malformedRecordNamesWhereAndWhat() {
        MalformedRecordException error = new MalformedRecordException(LINE_61, "expected 4 fields but found 3");

        assertEquals("LINE_A_shift01.log line 61: expected 4 fields but found 3", error.getMessage());
        assertEquals(LINE_61, error.location());
    }

    @Test
    void malformedRecordNamesAMissingLocation() {
        NullPointerException error = assertThrows(NullPointerException.class,
                () -> new MalformedRecordException(null, "expected 4 fields but found 3"));

        assertEquals("location", error.getMessage());
    }

    @Test
    void unknownRunTypeNamesWhereAndWhichType() {
        UnknownRunTypeException error = new UnknownRunTypeException(LINE_61, "REWORK");

        assertEquals("LINE_A_shift01.log line 61: unknown run type \"REWORK\"", error.getMessage());
        assertEquals("REWORK", error.runType());
    }

    @Test
    void unknownRunTypeNamesAMissingRunType() {
        NullPointerException error = assertThrows(NullPointerException.class,
                () -> new UnknownRunTypeException(LINE_61, null));

        assertEquals("runType", error.getMessage());
    }
}
