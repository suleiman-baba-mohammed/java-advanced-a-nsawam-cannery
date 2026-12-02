package com.nsawam.cannery.tally;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.nsawam.cannery.io.LogFiles;
import com.nsawam.cannery.record.RecordLocation;
import com.nsawam.cannery.record.UnknownRunTypeException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ShiftLogCounterTest {

    @TempDir
    Path dataDir;

    @Test
    void totalsShippableCasesPerProductionLine() throws IOException {
        Path log = writeLog(
                "LINE_A,LINE_A-S1-1,STANDARD,100",
                "LINE_A,LINE_A-S1-2,STANDARD,60",
                "LINE_B,LINE_B-S1-1,STANDARD,75");

        FileTally tally = new ShiftLogCounter(new LogFiles(dataDir)).count(log);

        assertEquals(Map.of("LINE_A", 160L, "LINE_B", 75L), tally.shippableByLine());
        assertEquals(0, tally.heldCases());
        assertEquals(Set.of(), tally.heldRunNotes());
    }

    @Test
    void countsHeldRunsApartWithOneNoteEach() throws IOException {
        Path log = writeLog(
                "LINE_A,LINE_A-S1-1,STANDARD,100",
                "LINE_A,LINE_A-S1-2,QUALITY_HOLD,40",
                "LINE_A,LINE_A-S1-3,QUALITY_HOLD,55");

        FileTally tally = new ShiftLogCounter(new LogFiles(dataDir)).count(log);

        assertEquals(Map.of("LINE_A", 100L), tally.shippableByLine());
        assertEquals(95, tally.heldCases());
        assertEquals(Set.of(
                "Held: 40 cases on LINE_A, run LINE_A-S1-2",
                "Held: 55 cases on LINE_A, run LINE_A-S1-3"), tally.heldRunNotes());
    }

    @Test
    void remembersWhereEachRunWasRecorded() throws IOException {
        Path log = writeLog(
                "LINE_A,LINE_A-S1-1,STANDARD,100",
                "LINE_A,LINE_A-S1-2,QUALITY_HOLD,40");

        FileTally tally = new ShiftLogCounter(new LogFiles(dataDir)).count(log);

        assertEquals(Map.of(
                "LINE_A-S1-1", new RecordLocation(log, 1),
                "LINE_A-S1-2", new RecordLocation(log, 2)), tally.runLocations());
    }

    @Test
    void rejectsARunRecordedTwiceInTheSameLog() throws IOException {
        Path log = writeLog(
                "LINE_A,LINE_A-S1-1,STANDARD,100",
                "LINE_A,LINE_A-S1-2,STANDARD,60",
                "LINE_A,LINE_A-S1-1,STANDARD,100");

        DuplicateRunException error = assertThrows(DuplicateRunException.class,
                () -> new ShiftLogCounter(new LogFiles(dataDir)).count(log));

        assertEquals("LINE_A-S1-1", error.runId());
        assertEquals(new RecordLocation(log, 1), error.firstSeen());
        assertEquals(new RecordLocation(log, 3), error.seenAgain());
    }

    @Test
    void closesTheLogAfterCountingIt() throws IOException {
        Path log = writeLog("LINE_A,LINE_A-S1-1,STANDARD,100");
        LogFiles logFiles = new LogFiles(dataDir);

        new ShiftLogCounter(logFiles).count(log);

        assertEquals(1, logFiles.readersOpened());
        assertEquals(1, logFiles.readersClosed());
    }

    @Test
    void rejectsAnUnknownRunTypeWithItsLocation() throws IOException {
        Path log = writeLog(
                "LINE_A,LINE_A-S1-1,STANDARD,100",
                "LINE_A,LINE_A-S1-2,REWORK,500");

        UnknownRunTypeException error = assertThrows(UnknownRunTypeException.class,
                () -> new ShiftLogCounter(new LogFiles(dataDir)).count(log));

        assertEquals(new RecordLocation(log, 2), error.location());
    }

    private Path writeLog(String... lines) throws IOException {
        return Files.write(dataDir.resolve("LINE_A_shift01.log"), List.of(lines));
    }
}
