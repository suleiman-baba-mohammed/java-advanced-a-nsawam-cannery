package com.nsawam.cannery;

import com.nsawam.cannery.exception.LogFileException;
import com.nsawam.cannery.exception.TallyException;
import com.nsawam.cannery.io.LogFiles;
import com.nsawam.cannery.tally.DailyTally;
import com.nsawam.cannery.tally.FileTally;
import com.nsawam.cannery.tally.ShiftLogCounter;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/**
 * The nightly production tally: reads the day's shift logs and totals the shippable
 * cases each production line produced. Quality-hold cases are counted apart, because
 * held stock cannot be shipped yet.
 *
 * <p>Each log is counted on a worker thread into its own immutable {@link FileTally},
 * returned through a {@link Future}. Only the calling thread combines the results, so
 * the workers share nothing they could overwrite. If any log fails, the tally fails
 * with that log's error instead of reporting partial totals.
 */
public class BatchTally {

    private static final int RUN_THREADS = 8;
    private static final long WORKER_TIMEOUT_MINUTES = 1;

    private final LogFiles logFiles;
    private final ShiftLogCounter counter;

    public BatchTally(LogFiles logFiles) {
        this.logFiles = Objects.requireNonNull(logFiles, "logFiles");
        this.counter = new ShiftLogCounter(logFiles);
    }

    /**
     * Counts every shift log using the given number of worker threads.
     *
     * @throws TallyException for the first log, in file-name order, that could not be
     *     counted; no totals are returned in that case
     */
    public DailyTally tally(int threads) throws IOException, InterruptedException {
        List<Path> logs = logFiles.list();
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            Map<Path, Future<FileTally>> pendingResults = new LinkedHashMap<>();
            for (Path log : logs) {
                pendingResults.put(log, pool.submit(() -> counter.count(log)));
            }
            pool.shutdown();
            pool.awaitTermination(WORKER_TIMEOUT_MINUTES, TimeUnit.MINUTES);
            List<FileTally> fileTallies = new ArrayList<>();
            for (Map.Entry<Path, Future<FileTally>> pending : pendingResults.entrySet()) {
                fileTallies.add(resultOf(pending.getKey(), pending.getValue()));
            }
            return DailyTally.combine(fileTallies);
        } finally {
            pool.shutdownNow();
        }
    }

    /** Waits for one log's result, turning a worker's failure into a {@link TallyException}. */
    private static FileTally resultOf(Path log, Future<FileTally> pendingResult) throws InterruptedException {
        try {
            return pendingResult.get();
        } catch (ExecutionException workerFailure) {
            Throwable cause = workerFailure.getCause();
            if (cause instanceof TallyException tallyFailure) {
                throw tallyFailure;
            }
            throw new LogFileException(log, cause);
        }
    }

    /** Runs the tally once and prints the report for the morning shift. */
    public void runOnce(PrintStream out) throws IOException, InterruptedException {
        DailyTally result = tally(RUN_THREADS);
        out.println("Shippable cases per line:");
        new TreeMap<>(result.shippableByLine()).forEach((k, v) -> out.println("  " + k + ": " + v));
        out.println("Held cases: " + result.heldCases() + " (" + result.heldRunCount() + " held runs)");
        out.println("Grand shippable total: " + result.grandShippableTotal());
    }
}
