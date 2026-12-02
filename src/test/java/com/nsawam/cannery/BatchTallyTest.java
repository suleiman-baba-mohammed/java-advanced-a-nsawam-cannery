package com.nsawam.cannery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.nsawam.cannery.harness.ExpectedTally;
import com.nsawam.cannery.harness.SampleDataGenerator;
import com.nsawam.cannery.io.LogFiles;
import com.nsawam.cannery.record.MalformedRecordException;
import com.nsawam.cannery.record.RecordLocation;
import com.nsawam.cannery.record.UnknownRunTypeException;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Pins down what the tally reports when no concurrency is involved. A single worker
 * thread avoids the races described in DIAGNOSIS.md, so these results are stable.
 */
class BatchTallyTest {

    private static final int SINGLE_THREAD = 1;

    @TempDir
    Path dataDir;

    @Test
    void singleThreadTallyMatchesTheKnownAnswer() throws Exception {
        ExpectedTally expected = new SampleDataGenerator(dataDir).generate();
        BatchTally job = new BatchTally(new LogFiles(dataDir));

        long grandTotal = job.tally(SINGLE_THREAD);

        assertEquals(expected.grandTotal(), grandTotal);
        assertEquals(expected.heldCases(), job.heldCases());
        assertEquals(expected.heldRunNotes(), job.heldRunCount());
    }

    @Test
    void countsStandardAndHeldRunsSeparately() throws Exception {
        writeLog("LINE_A_shift01.log",
                "LINE_A,LINE_A-S1-1,STANDARD,100",
                "LINE_A,LINE_A-S1-2,QUALITY_HOLD,40",
                "LINE_A,LINE_A-S1-3,STANDARD,60");
        writeLog("LINE_B_shift01.log",
                "LINE_B,LINE_B-S1-1,STANDARD,75");
        BatchTally job = new BatchTally(new LogFiles(dataDir));

        long grandTotal = job.tally(SINGLE_THREAD);

        assertEquals(235, grandTotal);
        assertEquals(40, job.heldCases());
        assertEquals(1, job.heldRunCount());
    }

    @Test
    void reportListsLinesInOrderThenHeldCasesThenGrandTotal() throws Exception {
        // One file means one worker, so the shared-map race (DIAGNOSIS.md, defect 1)
        // cannot lose an update while the report format is being checked.
        writeLog("MIXED_shift01.log",
                "LINE_B,LINE_B-S1-1,STANDARD,75",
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
    void refusesARunTypeItHasNotBeenTaughtToCount() throws Exception {
        Path log = writeLog("LINE_A_shift01.log",
                "LINE_A,LINE_A-S1-1,STANDARD,100",
                "LINE_A,LINE_A-S1-2,REWORK,500");
        BatchTally job = new BatchTally(new LogFiles(dataDir));

        UnknownRunTypeException error = assertThrows(UnknownRunTypeException.class, () -> job.processFile(log));

        assertEquals(new RecordLocation(log, 2), error.location());
    }

    @Test
    void refusesAMalformedLine() throws Exception {
        Path log = writeLog("LINE_A_shift01.log",
                "LINE_A,LINE_A-S1-1,STANDARD,100",
                "LINE_A,LINE_A-S1-2,STANDARD");
        BatchTally job = new BatchTally(new LogFiles(dataDir));

        MalformedRecordException error = assertThrows(MalformedRecordException.class, () -> job.processFile(log));

        assertEquals(new RecordLocation(log, 2), error.location());
    }

    @Test
    void closesEveryLogReaderItOpens() throws Exception {
        new SampleDataGenerator(dataDir).generate();
        LogFiles logFiles = new LogFiles(dataDir);

        new BatchTally(logFiles).tally(SINGLE_THREAD);

        assertEquals(SampleDataGenerator.FILES, logFiles.readersOpened());
        assertEquals(logFiles.readersOpened(), logFiles.readersClosed());
    }

    @Test
    void closesTheReaderEvenWhenALineIsRejected() throws Exception {
        Path log = writeLog("LINE_A_shift01.log", "LINE_A,LINE_A-S1-1,STANDARD");
        LogFiles logFiles = new LogFiles(dataDir);

        assertThrows(MalformedRecordException.class, () -> new BatchTally(logFiles).processFile(log));

        assertEquals(1, logFiles.readersOpened());
        assertEquals(1, logFiles.readersClosed());
    }

    private Path writeLog(String fileName, String... lines) throws IOException {
        return Files.write(dataDir.resolve(fileName), List.of(lines));
    }
}
