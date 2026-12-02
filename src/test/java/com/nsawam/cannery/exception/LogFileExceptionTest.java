package com.nsawam.cannery.exception;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class LogFileExceptionTest {

    private static final Path LOG = Path.of("data", "LINE_A_shift01.log");

    @Test
    void namesTheLogAndKeepsTheCause() {
        IOException cause = new IOException("disk error");

        LogFileException error = new LogFileException(LOG, cause);

        assertEquals("could not count LINE_A_shift01.log: java.io.IOException: disk error", error.getMessage());
        assertEquals(LOG, error.file());
        assertSame(cause, error.getCause());
    }

    @Test
    void namesAMissingFile() {
        NullPointerException error = assertThrows(NullPointerException.class,
                () -> new LogFileException(null, new IOException("disk error")));

        assertEquals("file", error.getMessage());
    }
}
