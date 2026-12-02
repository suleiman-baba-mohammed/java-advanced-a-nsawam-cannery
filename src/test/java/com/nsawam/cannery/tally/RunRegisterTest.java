package com.nsawam.cannery.tally;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.nsawam.cannery.record.RecordLocation;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;

class RunRegisterTest {

    private static final Path LOG = Path.of("LINE_A_shift01.log");

    @Test
    void keepsTheLocationOfEveryDistinctRun() {
        RunRegister runs = new RunRegister();

        runs.record("LINE_A-S1-1", new RecordLocation(LOG, 1));
        runs.record("LINE_A-S1-2", new RecordLocation(LOG, 2));

        assertEquals(Map.of(
                "LINE_A-S1-1", new RecordLocation(LOG, 1),
                "LINE_A-S1-2", new RecordLocation(LOG, 2)), runs.locations());
    }

    @Test
    void refusesARunItHasAlreadySeenAndKeepsTheFirstLocation() {
        RunRegister runs = new RunRegister();
        runs.record("LINE_A-S1-1", new RecordLocation(LOG, 1));

        DuplicateRunException error = assertThrows(DuplicateRunException.class,
                () -> runs.record("LINE_A-S1-1", new RecordLocation(LOG, 7)));

        assertEquals(new RecordLocation(LOG, 1), error.firstSeen());
        assertEquals(new RecordLocation(LOG, 7), error.seenAgain());
        assertEquals(Map.of("LINE_A-S1-1", new RecordLocation(LOG, 1)), runs.locations());
    }
}
