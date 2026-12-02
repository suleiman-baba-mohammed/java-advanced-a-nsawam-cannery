package com.nsawam.cannery.harness;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ExpectedTallyTest {

    @TempDir
    Path dataDir;

    @Test
    void readsBackWhatWasWritten() throws IOException {
        ExpectedTally expected = new ExpectedTally(822_257, 73_815, 740);

        expected.writeTo(dataDir);

        assertEquals("822257,73815,740\n", Files.readString(dataDir.resolve(ExpectedTally.FILE_NAME)));
        assertEquals(expected, ExpectedTally.readFrom(dataDir));
    }

    @Test
    void rejectsAFileWithTheWrongNumberOfValues() throws IOException {
        Files.writeString(dataDir.resolve(ExpectedTally.FILE_NAME), "822257,73815\n");

        assertThrows(IllegalStateException.class, () -> ExpectedTally.readFrom(dataDir));
    }

    @Test
    void matchesOnlyWhenAllThreeValuesAreEqual() {
        ExpectedTally expected = new ExpectedTally(100, 20, 3);

        assertTrue(expected.matches(100, 20, 3));
        assertFalse(expected.matches(99, 20, 3));
        assertFalse(expected.matches(100, 19, 3));
        assertFalse(expected.matches(100, 20, 2));
    }
}
