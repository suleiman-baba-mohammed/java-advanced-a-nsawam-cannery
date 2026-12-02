package com.nsawam.cannery;

import com.nsawam.cannery.exception.LogFileException;
import com.nsawam.cannery.exception.TallyException;
import com.nsawam.cannery.exception.TallyTimeoutException;
import com.nsawam.cannery.io.LogFiles;
import com.nsawam.cannery.tally.DailyTally;
import com.nsawam.cannery.tally.FileTally;
import com.nsawam.cannery.tally.LogCounter;
import com.nsawam.cannery.tally.ShiftLogCounter;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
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
 * the workers share nothing they could overwrite. If any log fails, or the workers do
 * not finish within the time limit, the tally fails instead of reporting partial totals.
 */
public final class BatchTally {

    static final Duration DEFAULT_TIME_LIMIT = Duration.ofMinutes(1);

    private final LogFiles logFiles;
    private final LogCounter counter;
    private final Duration timeLimit;

    public BatchTally(LogFiles logFiles) {
        this(logFiles, new ShiftLogCounter(logFiles), DEFAULT_TIME_LIMIT);
    }

    BatchTally(LogFiles logFiles, LogCounter counter, Duration timeLimit) {
        this.logFiles = Objects.requireNonNull(logFiles, "logFiles");
        this.counter = Objects.requireNonNull(counter, "counter");
        this.timeLimit = Objects.requireNonNull(timeLimit, "timeLimit");
        if (timeLimit.isNegative() || timeLimit.isZero()) {
            throw new IllegalArgumentException("timeLimit must be positive but was " + timeLimit);
        }
    }

    /**
     * Counts every shift log using the given number of worker threads.
     *
     * @throws IllegalArgumentException if {@code threads} is below 1
     * @throws TallyTimeoutException if the workers do not finish within the time limit
     * @throws TallyException for the first log, in file-name order, that could not be
     *     counted; no totals are returned in either case
     */
    public DailyTally tally(int threads) throws IOException, InterruptedException {
        if (threads < 1) {
            throw new IllegalArgumentException("threads must be at least 1 but was " + threads);
        }
        List<Path> logs = logFiles.list();
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            Map<Path, Future<FileTally>> pendingResults = new LinkedHashMap<>();
            for (Path log : logs) {
                pendingResults.put(log, pool.submit(() -> counter.count(log)));
            }
            pool.shutdown();
            if (!pool.awaitTermination(timeLimit.toMillis(), TimeUnit.MILLISECONDS)) {
                long unfinished = pendingResults.values().stream().filter(result -> !result.isDone()).count();
                throw new TallyTimeoutException(timeLimit, unfinished, logs.size());
            }
            List<FileTally> fileTallies = new ArrayList<>();
            for (Map.Entry<Path, Future<FileTally>> pending : pendingResults.entrySet()) {
                fileTallies.add(resultOf(pending.getKey(), pending.getValue()));
            }
            return DailyTally.combine(fileTallies);
        } finally {
            // Stops any worker still running, including after a timeout or a failure.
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
}
