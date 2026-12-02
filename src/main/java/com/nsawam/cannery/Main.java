package com.nsawam.cannery;

import com.nsawam.cannery.harness.ExpectedTally;
import com.nsawam.cannery.harness.SampleDataGenerator;
import com.nsawam.cannery.harness.StressHarness;
import com.nsawam.cannery.io.LogFiles;
import com.nsawam.cannery.report.TallyReport;
import com.nsawam.cannery.tally.DailyTally;

/**
 * Command-line entry point.
 *
 * <ul>
 *   <li>{@code run} (the default): tally the logs once and print the report</li>
 *   <li>{@code stress [runs] [threads]}: repeat the tally and count wrong results</li>
 *   <li>{@code generate}: rewrite the sample logs and their expected answer</li>
 * </ul>
 */
public final class Main {

    private static final int DEFAULT_STRESS_RUNS = 200;
    private static final int DEFAULT_STRESS_THREADS = 16;
    private static final int RUN_THREADS = 8;

    private Main() {
    }

    public static void main(String[] args) throws Exception {
        String command = args.length > 0 ? args[0] : "run";
        LogFiles logFiles = new LogFiles(LogFiles.DEFAULT_DATA_DIR);
        switch (command) {
            case "generate" -> generate(logFiles);
            case "stress" -> new StressHarness(logFiles, System.out).run(
                    intArgument(args, 1, DEFAULT_STRESS_RUNS),
                    intArgument(args, 2, DEFAULT_STRESS_THREADS));
            default -> runOnce(logFiles);
        }
    }

    private static void runOnce(LogFiles logFiles) throws Exception {
        DailyTally tally = new BatchTally(logFiles).tally(RUN_THREADS);
        new TallyReport(System.out).print(tally);
    }

    private static void generate(LogFiles logFiles) throws Exception {
        ExpectedTally expected = new SampleDataGenerator(logFiles.dataDir()).generate();
        System.out.println("Generated " + SampleDataGenerator.FILES + " files. Expected: grand total "
                + expected.grandTotal()
                + ", held cases " + expected.heldCases() + ", " + expected.heldRunNotes()
                + " held-run notes.");
    }

    private static int intArgument(String[] args, int index, int defaultValue) {
        return args.length > index ? Integer.parseInt(args[index]) : defaultValue;
    }
}
