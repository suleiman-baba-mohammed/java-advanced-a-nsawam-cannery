package com.nsawam.cannery;

import com.nsawam.cannery.exception.TallyException;
import com.nsawam.cannery.harness.ExpectedTally;
import com.nsawam.cannery.harness.SampleDataGenerator;
import com.nsawam.cannery.harness.StressHarness;
import com.nsawam.cannery.io.LogFiles;
import com.nsawam.cannery.report.TallyReport;
import com.nsawam.cannery.tally.DailyTally;
import java.io.IOException;
import java.io.PrintStream;
import java.util.Objects;

/**
 * Carries out one command-line request and returns the process exit code.
 *
 * <ul>
 *   <li>{@code run} (the default): tally the logs once and print the report</li>
 *   <li>{@code stress [runs] [threads]}: repeat the tally and count wrong results; both
 *       numbers must be whole numbers above zero</li>
 *   <li>{@code generate}: rewrite the sample logs and their expected answer</li>
 * </ul>
 *
 * <p>If the tally cannot be trusted, {@code run} prints no report at all: one line goes
 * to the error stream and the exit code is {@link #EXIT_TALLY_FAILED}, so a scheduler
 * can raise an alert.
 */
public final class TallyCommandLine {

    public static final int EXIT_OK = 0;
    public static final int EXIT_TALLY_FAILED = 1;
    /** The same code as a failed tally: either way the command did not do its job. */
    public static final int EXIT_BAD_ARGUMENTS = 1;

    private static final int RUN_THREADS = 8;
    private static final int DEFAULT_STRESS_RUNS = 200;
    private static final int DEFAULT_STRESS_THREADS = 16;

    private final LogFiles logFiles;
    private final PrintStream out;
    private final PrintStream err;

    public TallyCommandLine(LogFiles logFiles, PrintStream out, PrintStream err) {
        this.logFiles = Objects.requireNonNull(logFiles, "logFiles");
        this.out = Objects.requireNonNull(out, "out");
        this.err = Objects.requireNonNull(err, "err");
    }

    public int execute(String[] args) throws IOException, InterruptedException {
        String command = args.length > 0 ? args[0] : "run";
        return switch (command) {
            case "generate" -> generate();
            case "stress" -> stress(args);
            default -> runOnce();
        };
    }

    private int runOnce() throws InterruptedException {
        try {
            DailyTally tally = new BatchTally(logFiles).tally(RUN_THREADS);
            new TallyReport(out).print(tally);
            return EXIT_OK;
        } catch (TallyException | IOException failure) {
            err.println("Tally FAILED, no totals reported: " + failure.getMessage());
            return EXIT_TALLY_FAILED;
        }
    }

    private int stress(String[] args) throws IOException, InterruptedException {
        int runs;
        int threads;
        try {
            runs = positiveIntArgument(args, 1, "runs", DEFAULT_STRESS_RUNS);
            threads = positiveIntArgument(args, 2, "threads", DEFAULT_STRESS_THREADS);
        } catch (IllegalArgumentException badArgument) {
            err.println("Usage: stress [runs] [threads]; " + badArgument.getMessage());
            return EXIT_BAD_ARGUMENTS;
        }
        new StressHarness(logFiles, out).run(runs, threads);
        return EXIT_OK;
    }

    private int generate() throws IOException {
        ExpectedTally expected = new SampleDataGenerator(logFiles.dataDir()).generate();
        out.println("Generated " + SampleDataGenerator.FILES + " files. Expected: grand total "
                + expected.grandTotal() + ", held cases " + expected.heldCases() + ", "
                + expected.heldRunNotes() + " held-run notes.");
        return EXIT_OK;
    }

    private static int positiveIntArgument(String[] args, int index, String name, int defaultValue) {
        if (args.length <= index) {
            return defaultValue;
        }
        String value = args[index];
        IllegalArgumentException notPositive = new IllegalArgumentException(
                name + " must be a whole number above zero but was \"" + value + "\"");
        int number;
        try {
            number = Integer.parseInt(value);
        } catch (NumberFormatException notANumber) {
            throw notPositive;
        }
        if (number < 1) {
            throw notPositive;
        }
        return number;
    }
}
