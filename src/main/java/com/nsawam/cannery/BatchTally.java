package com.nsawam.cannery;

import com.nsawam.cannery.io.LogFiles;
import com.nsawam.cannery.tally.FileTally;
import com.nsawam.cannery.tally.ShiftLogCounter;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * The nightly production tally: reads the day's shift logs and totals the shippable
 * cases each production line produced. Quality-hold cases are counted apart, because
 * held stock cannot be shipped yet.
 *
 * <p>Each log is counted by a {@link ShiftLogCounter} into its own result, but those
 * results are still added into shared fields by the worker threads, so the concurrency
 * defects listed in DIAGNOSIS.md are still present.
 */
public class BatchTally {

    private static final int RUN_THREADS = 8;
    private static final long WORKER_TIMEOUT_MINUTES = 1;

    private final LogFiles logFiles;
    private final ShiftLogCounter counter;

    // Shared tallies. These are final, so they are safe to share... right?
    final Map<String, Long> totals = new HashMap<>();   // shippable cases per production line
    long heldCases = 0;                                   // quality-hold cases, counted apart
    final List<String> warnings = new ArrayList<>();     // one note per held run, for the morning shift

    public BatchTally(LogFiles logFiles) {
        this.logFiles = Objects.requireNonNull(logFiles, "logFiles");
        this.counter = new ShiftLogCounter(logFiles);
    }

    // Count one log file and add its result to the shared tallies. A line that cannot be
    // parsed throws MalformedRecordException or UnknownRunTypeException.
    void processFile(Path f) {
        try {
            addToSharedTallies(counter.count(f));
        } catch (IOException e) {
            System.out.println("could not read " + f + ": " + e.getMessage());
        }
    }

    // Still unsafe: every worker adds into the same fields at once (DIAGNOSIS.md, defect 1).
    private void addToSharedTallies(FileTally fileTally) {
        fileTally.shippableByLine().forEach(
                (line, cases) -> totals.put(line, totals.getOrDefault(line, 0L) + cases));
        heldCases = heldCases + fileTally.heldCases();
        fileTally.heldRunNotes().forEach(this::addWarning);
    }

    void addWarning(String msg) {
        boolean seen = false;
        for (String w : warnings) {
            if (w.equals(msg)) { seen = true; break; }
        }
        if (!seen) warnings.add(msg);
    }

    /** Tallies every shift log using the given number of worker threads. */
    public long tally(int threads) throws IOException, InterruptedException {
        totals.clear(); heldCases = 0; warnings.clear();
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        for (Path f : logFiles.list()) pool.execute(() -> processFile(f));
        pool.shutdown();
        pool.awaitTermination(WORKER_TIMEOUT_MINUTES, TimeUnit.MINUTES);
        long grand = 0;
        for (long v : totals.values()) grand += v;
        return grand;
    }

    /** Runs the tally once and prints the report for the morning shift. */
    public void runOnce(PrintStream out) throws IOException, InterruptedException {
        long grand = tally(RUN_THREADS);
        out.println("Shippable cases per line:");
        new TreeMap<>(totals).forEach((k, v) -> out.println("  " + k + ": " + v));
        out.println("Held cases: " + heldCases + " (" + warnings.size() + " held runs)");
        out.println("Grand shippable total: " + grand);
    }

    public long heldCases() {
        return heldCases;
    }

    public int heldRunCount() {
        return warnings.size();
    }
}
