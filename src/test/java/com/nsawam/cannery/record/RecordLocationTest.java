package com.nsawam.cannery.record;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class RecordLocationTest {

    @Test
    void describesItselfByFileNameAndLineNumber() {
        RecordLocation location = new RecordLocation(Path.of("data", "LINE_C_shift12.log"), 17);

        assertEquals("LINE_C_shift12.log line 17", location.toString());
    }

    @Test
    void rejectsALineNumberBelowOne() {
        assertThrows(IllegalArgumentException.class,
                () -> new RecordLocation(Path.of("LINE_A_shift01.log"), 0));
    }
}
