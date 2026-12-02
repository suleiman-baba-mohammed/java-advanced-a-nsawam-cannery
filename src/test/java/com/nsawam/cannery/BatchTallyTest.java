package com.nsawam.cannery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.nsawam.cannery.exception.LogFileException;
import com.nsawam.cannery.harness.ExpectedTally;
import com.nsawam.cannery.harness.SampleDataGenerator;
import com.nsawam.cannery.io.LogFiles;
import com.nsawam.cannery.record.MalformedRecordException;
import com.nsawam.cannery.record.RecordLocation;
import com.nsawam.cannery.record.UnknownRunTypeException;
import com.nsawam.cannery.tally.DailyTally;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BatchTallyTest {

    private static final int SINGLE_THREAD = 1;
    private static final int STRESS_THREADS = 16;
    private static final int STRESS_REPEATS = 50;

    @TempDir
    Path dataDir;

    @Test
    void singleThreadTallyMatchesTheKnownAnswer() throws Exception {
        ExpectedTally expected = new SampleDataGenerator(dataDir).generate();

        DailyTally result = new BatchTally(new LogFiles(dataDir)).tally(SINGLE_THREAD);

        assertMatches(expected, result);
    }

    @Test
    void manyThreadsGiveTheKnownAnswerEveryTime() throws Exception {
        ExpectedTally expected = new SampleDataGenerator(dataDir).generate();
        BatchTally job = new BatchTally(new LogFiles(dataDir));

        for (int repeat = 1; repeat <= STRESS_REPEATS; repeat++) {
            DailyTally result = job.tally(STRESS_THREADS);

            assertEquals(expected.grandTotal(), result.grandShippableTotal(), "grand total on repeat " + repeat);
            assertEquals(expected.heldCases(), result.heldCases(), "held cases on repeat " + repeat);
            assertEquals(expected.heldRunNotes(), result.heldRunCount(), "held runs on repeat " + repeat);
        }
    }

    @Test
    void countsStandardAndHeldRunsSeparately() throws Exception {
        writeLog("LINE_A_shift01.log",
                "LINE_A,LINE_A-S1-1,STANDARD,100",
                "LINE_A,LINE_A-S1-2,QUALITY_HOLD,40",
                "LINE_A,LINE_A-S1-3,STANDARD,60");
        writeLog("LINE_B_shift01.log",
                "LINE_B,LINE_B-S1-1,STANDARD,75");

        DailyTally result = new BatchTally(new LogFiles(dataDir)).tally(STRESS_THREADS);

        assertEquals(235, result.grandShippableTotal());
        assertEquals(40, result.heldCases());
        assertEquals(1, result.heldRunCount());
    }

    @Test
    void reportListsLinesInOrderThenHeldCasesThenGrandTotal() throws Exception {
        writeLog("LINE_B_shift01.log", "LINE_B,LINE_B-S1-1,STANDARD,75");
        writeLog("LINE_A_shift01.log",
                "LINE_A,LINE_A-S1-1,STANDARD,100",
                "LINE_A,LINE_A-S1-2,QUALITY_HOLD,40");
        ByteArrayOutputStream captured = new ByteArrayOutputStream();

        new BatchTally(new LogFiles(dataDir)).runOnce(new PrintStream(captured, true, StandardCharsets.UTF_8));

        assertEquals(String.join(System.lineSeparator(),
                "Shippable cases per line:",
                "  LINE_A: 100",
                "  LINE_B: 75",
                "Held cases: 40 (1 held runs)",
                "Grand shippable total: 175",
                ""), captured.toString(StandardCharsets.UTF_8));
    }

    @Test
    void failsWithTheUnknownRunTypeInsteadOfDroppingIt() throws Exception {
        writeLog("LINE_A_shift01.log", "LINE_A,LINE_A-S1-1,STANDARD,100");
        Path rework = writeLog("LINE_B_shift01.log",
                "LINE_B,LINE_B-S1-1,STANDARD,75",
                "LINE_B,LINE_B-S1-2,REWORK,500");

        UnknownRunTypeException error = assertThrows(UnknownRunTypeException.class,
                () -> new BatchTally(new LogFiles(dataDir)).tally(STRESS_THREADS));

        assertEquals(new RecordLocation(rework, 2), error.location());
    }

    @Test
    void failsWithTheMalformedLineAndStillClosesEveryReader() throws Exception {
        writeLog("LINE_A_shift01.log", "LINE_A,LINE_A-S1-1,STANDARD,100");
        Path broken = writeLog("LINE_B_shift01.log", "LINE_B,LINE_B-S1-1,STANDARD");
        LogFiles logFiles = new LogFiles(dataDir);

        MalformedRecordException error = assertThrows(MalformedRecordException.class,
                () -> new BatchTally(logFiles).tally(STRESS_THREADS));

        assertEquals(new RecordLocation(broken, 1), error.location());
        assertEquals(logFiles.readersOpened(), logFiles.readersClosed());
    }

    @Test
    void failsNamingALogThatCannotBeRead() throws Exception {
        writeLog("LINE_A_shift01.log", "LINE_A,LINE_A-S1-1,STANDARD,100");
        Path unreadable = Files.createDirectory(dataDir.resolve("LINE_B_shift01.log"));

        LogFileException error = assertThrows(LogFileException.class,
                () -> new BatchTally(new LogFiles(dataDir)).tally(STRESS_THREADS));

        assertEquals(unreadable, error.file());
        assertInstanceOf(IOException.class, error.getCause());
    }

    @Test
    void reportsTheFirstBadLogInFileNameOrder() throws Exception {
        Path first = writeLog("LINE_A_shift01.log", "LINE_A,LINE_A-S1-1,REWORK,10");
        writeLog("LINE_B_shift01.log", "LINE_B,LINE_B-S1-1,REWORK,20");

        UnknownRunTypeException error = assertThrows(UnknownRunTypeException.class,
                () -> new BatchTally(new LogFiles(dataDir)).tally(STRESS_THREADS));

        assertEquals(first, error.location().file());
    }

    @Test
    void closesEveryLogReaderItOpens() throws Exception {
        new SampleDataGenerator(dataDir).generate();
        LogFiles logFiles = new LogFiles(dataDir);

        new BatchTally(logFiles).tally(STRESS_THREADS);

        assertEquals(SampleDataGenerator.FILES, logFiles.readersOpened());
        assertEquals(logFiles.readersOpened(), logFiles.readersClosed());
    }

    private static void assertMatches(ExpectedTally expected, DailyTally result) {
        assertEquals(expected.grandTotal(), result.grandShippableTotal());
        assertEquals(expected.heldCases(), result.heldCases());
        assertEquals(expected.heldRunNotes(), result.heldRunCount());
    }

    private Path writeLog(String fileName, String... lines) throws IOException {
        return Files.write(dataDir.resolve(fileName), List.of(lines));
    }
}
