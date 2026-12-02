package com.nsawam.cannery.harness;

import com.nsawam.cannery.BatchTally;
import com.nsawam.cannery.io.LogFiles;
import com.nsawam.cannery.tally.DailyTally;
import java.io.IOException;
import java.io.PrintStream;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Runs the tally many times and compares every result with the known correct answer,
 * so failures that only appear under concurrency can be reproduced and counted.
 */
public final class StressHarness {

    private static final int MAX_FAILED_RUNS_SHOWN = 10;

    private final LogFiles logFiles;
    private final PrintStream out;

    public StressHarness(LogFiles logFiles, PrintStream out) {
        this.logFiles = Objects.requireNonNull(logFiles, "logFiles");
        this.out = Objects.requireNonNull(out, "out");
    }

    public void run(int runs, int threads) throws IOException, InterruptedException {
        ExpectedTally expected = ExpectedTally.readFrom(logFiles.dataDir());
        AtomicInteger crashedWorkers = new AtomicInteger();
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> crashedWorkers.incrementAndGet());
        logFiles.resetReaderCounts();
        int wrong = 0;
        int crashedRuns = 0;
        int shown = 0;
        for (int i = 0; i < runs; i++) {
            int crashesBefore = crashedWorkers.get();
            DailyTally result = new BatchTally(logFiles).tally(threads);
            long grand = result.grandShippableTotal();
            boolean crashed = crashedWorkers.get() > crashesBefore;
            boolean bad = !expected.matches(grand, result.heldCases(), result.heldRunCount());
            if (crashed) crashedRuns++;
            if (bad) wrong++;
            if ((crashed || bad) && shown++ < MAX_FAILED_RUNS_SHOWN) {
                out.println("run " + i + ": grand " + grand + " (expected " + expected.grandTotal()
                        + "), held cases " + result.heldCases() + " (expected " + expected.heldCases()
                        + "), held-run notes " + result.heldRunCount() + " (expected " + expected.heldRunNotes()
                        + ")" + (crashed ? ", a worker thread crashed" : ""));
            }
        }
        out.println("--- " + runs + " runs on " + threads + " threads: " + wrong + " wrong, "
                + crashedRuns + " with a crashed worker, " + (runs - wrong) + " correct");
        out.println("--- log readers opened: " + logFiles.readersOpened()
                + ", closed: " + logFiles.readersClosed());
    }
}
