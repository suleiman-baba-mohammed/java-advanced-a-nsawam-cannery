package com.nsawam.cannery.harness;

import com.nsawam.cannery.BatchTally;
import com.nsawam.cannery.exception.TallyException;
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

    /**
     * Runs the tally {@code runs} times and prints how many runs were wrong, had a
     * worker thread die, or refused to report (failed loudly), plus the reader counts.
     */
    public void run(int runs, int threads) throws IOException, InterruptedException {
        ExpectedTally expected = ExpectedTally.readFrom(logFiles.dataDir());
        AtomicInteger crashedWorkers = new AtomicInteger();
        Thread.UncaughtExceptionHandler previousHandler = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> crashedWorkers.incrementAndGet());
        logFiles.resetReaderCounts();
        int wrong = 0;
        int crashedRuns = 0;
        int failedLoudly = 0;
        int shown = 0;
        try {
            for (int i = 0; i < runs; i++) {
                int crashesBefore = crashedWorkers.get();
                String problem = null;
                try {
                    DailyTally result = new BatchTally(logFiles).tally(threads);
                    if (!matches(expected, result)) {
                        wrong++;
                        problem = describeWrongResult(expected, result);
                    }
                } catch (TallyException refusal) {
                    failedLoudly++;
                    problem = "failed loudly: " + refusal.getMessage();
                }
                boolean crashed = crashedWorkers.get() > crashesBefore;
                if (crashed) {
                    crashedRuns++;
                    problem = (problem == null ? "correct" : problem) + ", a worker thread crashed";
                }
                if (problem != null && shown++ < MAX_FAILED_RUNS_SHOWN) {
                    out.println("run " + i + ": " + problem);
                }
            }
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(previousHandler);
        }
        out.println("--- " + runs + " runs on " + threads + " threads: " + wrong + " wrong, "
                + crashedRuns + " with a crashed worker, " + failedLoudly + " failed loudly, "
                + (runs - wrong - failedLoudly) + " correct");
        out.println("--- log readers opened: " + logFiles.readersOpened()
                + ", closed: " + logFiles.readersClosed());
    }

    private static boolean matches(ExpectedTally expected, DailyTally result) {
        return expected.matches(result.grandShippableTotal(), result.heldCases(), result.heldRunCount());
    }

    private static String describeWrongResult(ExpectedTally expected, DailyTally result) {
        return "grand " + result.grandShippableTotal() + " (expected " + expected.grandTotal()
                + "), held cases " + result.heldCases() + " (expected " + expected.heldCases()
                + "), held-run notes " + result.heldRunCount() + " (expected " + expected.heldRunCount() + ")";
    }
}
