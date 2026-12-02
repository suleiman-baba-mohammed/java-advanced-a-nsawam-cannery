package com.nsawam.cannery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.nsawam.cannery.exception.LogFileException;
import com.nsawam.cannery.exception.TallyTimeoutException;
import com.nsawam.cannery.harness.ExpectedTally;
import com.nsawam.cannery.harness.SampleDataGenerator;
import com.nsawam.cannery.io.LogFiles;
import com.nsawam.cannery.record.MalformedRecordException;
import com.nsawam.cannery.record.RecordLocation;
import com.nsawam.cannery.record.UnknownRunTypeException;
import com.nsawam.cannery.tally.DailyTally;
import com.nsawam.cannery.tally.DuplicateRunException;
import com.nsawam.cannery.tally.FileTally;
import com.nsawam.cannery.tally.LogCounter;
import com.nsawam.cannery.tally.ShiftLogCounter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BatchTallyTest {

    private static final int SINGLE_THREAD = 1;
    private static final int STRESS_THREADS = 16;
    private static final int STRESS_REPEATS = 50;
    private static final Duration SHORT_TIME_LIMIT = Duration.ofMillis(200);
    private static final long WORKER_STOP_WAIT_SECONDS = 5;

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
            assertEquals(expected.heldRunCount(), result.heldRunCount(), "held runs on repeat " + repeat);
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
    void failsWhenALogWasCopiedInsteadOfCountingItTwice() throws Exception {
        new SampleDataGenerator(dataDir).generate();
        Path original = dataDir.resolve("LINE_A_shift01.log");
        Path copy = Files.copy(original, dataDir.resolve("LINE_A_shift01_copy.log"));

        DuplicateRunException error = assertThrows(DuplicateRunException.class,
                () -> new BatchTally(new LogFiles(dataDir)).tally(STRESS_THREADS));

        assertEquals("LINE_A-S1-1", error.runId());
        assertEquals(new RecordLocation(original, 1), error.firstSeen());
        assertEquals(new RecordLocation(copy, 1), error.seenAgain());
    }

    @Test
    void closesEveryLogReaderItOpens() throws Exception {
        new SampleDataGenerator(dataDir).generate();
        LogFiles logFiles = new LogFiles(dataDir);

        new BatchTally(logFiles).tally(STRESS_THREADS);

        assertEquals(SampleDataGenerator.FILES, logFiles.readersOpened());
        assertEquals(logFiles.readersOpened(), logFiles.readersClosed());
    }

    @Test
    void failsInsteadOfReportingPartialTotalsWhenWorkersRunPastTheTimeLimit() throws Exception {
        writeLog("LINE_A_shift01.log", "LINE_A,LINE_A-S1-1,STANDARD,100");
        writeLog("LINE_B_shift01.log", "LINE_B,LINE_B-S1-1,STANDARD,75");
        CountDownLatch slowWorkerStopped = new CountDownLatch(1);
        LogCounter stuckOnLineB = log -> {
            if (log.getFileName().toString().startsWith("LINE_B")) {
                waitUntilInterrupted(slowWorkerStopped);
            }
            return new FileTally(Map.of("LINE_A", 100L), 0, Set.of(), Map.of());
        };
        BatchTally job = new BatchTally(new LogFiles(dataDir), stuckOnLineB, SHORT_TIME_LIMIT);

        TallyTimeoutException error = assertThrows(TallyTimeoutException.class, () -> job.tally(STRESS_THREADS));

        assertEquals(1, error.unfinishedLogs());
        assertTrue(slowWorkerStopped.await(WORKER_STOP_WAIT_SECONDS, TimeUnit.SECONDS),
                "the unfinished worker should be told to stop");
    }

    @Test
    void reportsAnUnexpectedWorkerFailureAgainstItsLog() throws Exception {
        Path log = writeLog("LINE_A_shift01.log", "LINE_A,LINE_A-S1-1,STANDARD,100");
        IllegalStateException bug = new IllegalStateException("unexpected");
        LogCounter failing = ignored -> {
            throw bug;
        };
        BatchTally job = new BatchTally(new LogFiles(dataDir), failing, BatchTally.DEFAULT_TIME_LIMIT);

        LogFileException error = assertThrows(LogFileException.class, () -> job.tally(STRESS_THREADS));

        assertEquals(log, error.file());
        assertSame(bug, error.getCause());
    }

    @Test
    void rejectsFewerThanOneThread() {
        BatchTally job = new BatchTally(new LogFiles(dataDir));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () -> job.tally(0));

        assertEquals("threads must be at least 1 but was 0", error.getMessage());
    }

    @Test
    void rejectsATimeLimitThatIsNotPositive() {
        LogFiles logFiles = new LogFiles(dataDir);
        ShiftLogCounter counter = new ShiftLogCounter(logFiles);

        assertThrows(IllegalArgumentException.class, () -> new BatchTally(logFiles, counter, Duration.ZERO));
    }

    private static void waitUntilInterrupted(CountDownLatch stopped) {
        try {
            Thread.sleep(Long.MAX_VALUE);
        } catch (InterruptedException expected) {
            stopped.countDown();
        }
    }

    private static void assertMatches(ExpectedTally expected, DailyTally result) {
        assertEquals(expected.grandTotal(), result.grandShippableTotal());
        assertEquals(expected.heldCases(), result.heldCases());
        assertEquals(expected.heldRunCount(), result.heldRunCount());
    }

    private Path writeLog(String fileName, String... lines) throws IOException {
        return Files.write(dataDir.resolve(fileName), List.of(lines));
    }
}
