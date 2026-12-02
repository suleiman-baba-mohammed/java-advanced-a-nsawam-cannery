package com.nsawam.cannery;

import com.nsawam.cannery.io.LogFiles;
import java.io.BufferedReader;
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
 * <p>This is the original implementation, moved unchanged into its own class. The
 * defects listed in DIAGNOSIS.md are still present.
 */
public class BatchTally {

    private static final int RUN_THREADS = 8;
    private static final long WORKER_TIMEOUT_MINUTES = 1;

    private final LogFiles logFiles;

    // Shared tallies. These are final, so they are safe to share... right?
    final Map<String, Long> totals = new HashMap<>();   // shippable cases per production line
    long heldCases = 0;                                   // quality-hold cases, counted apart
    final List<String> warnings = new ArrayList<>();     // one note per held run, for the morning shift

    public BatchTally(LogFiles logFiles) {
        this.logFiles = Objects.requireNonNull(logFiles, "logFiles");
    }

    // Read one log file and add its records to the shared tallies.
    void processFile(Path f) {
        try {
            BufferedReader r = logFiles.open(f);
            String line;
            while ((line = r.readLine()) != null) {
                String[] p = line.split(",");
                String key = p[0];
                String id = p[1];
                String type = p[2];
                long value = Long.parseLong(p[3]);
                if (type.equals("STANDARD")) {
                    totals.put(key, totals.getOrDefault(key, 0L) + value);
                } else if (type.equals("QUALITY_HOLD")) {
                    heldCases = heldCases + value;
                    addWarning("Held: " + value + " cases on " + key + ", run " + id);
                }
            }
        } catch (IOException e) {
            System.out.println("could not read " + f + ": " + e.getMessage());
        }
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
