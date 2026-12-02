package com.nsawam.cannery.harness;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Objects;
import java.util.Random;
import java.util.Set;

/**
 * Writes a repeatable set of sample shift logs and the matching {@code EXPECTED.txt}.
 * A fixed random seed means the same files are produced every time.
 */
public final class SampleDataGenerator {

    public static final int FILES = 150;
    static final int RECORDS_PER_FILE = 60;

    private static final long SEED = 42;
    private static final int PRODUCTION_LINES = 3;
    private static final int MIN_CASES = 40;
    private static final int CASES_RANGE = 121;
    private static final int ONE_IN_N_RUNS_HELD = 12;

    private final Path dataDir;

    public SampleDataGenerator(Path dataDir) {
        this.dataDir = Objects.requireNonNull(dataDir, "dataDir");
    }

    /** Replaces every log in the folder with fresh sample data and returns its answer. */
    public ExpectedTally generate() throws IOException {
        Files.createDirectories(dataDir);
        deleteExistingLogs();
        Random random = new Random(SEED);
        long expectedGrandTotal = 0;
        long expectedHeldCases = 0;
        Set<String> expectedHeldRunNotes = new HashSet<>();
        for (int fileIndex = 0; fileIndex < FILES; fileIndex++) {
            StringBuilder logText = new StringBuilder();
            String lineId = "LINE_" + (char) ('A' + (fileIndex % PRODUCTION_LINES));
            int shift = fileIndex / PRODUCTION_LINES + 1;
            for (int runNumber = 1; runNumber <= RECORDS_PER_FILE; runNumber++) {
                String runId = lineId + "-S" + shift + "-" + runNumber;
                long cases = MIN_CASES + random.nextInt(CASES_RANGE);
                if (random.nextInt(ONE_IN_N_RUNS_HELD) == 0) {
                    appendRecord(logText, lineId, runId, "QUALITY_HOLD", cases);
                    expectedHeldCases += cases;
                    expectedHeldRunNotes.add("Held: " + cases + " cases on " + lineId + ", run " + runId);
                } else {
                    appendRecord(logText, lineId, runId, "STANDARD", cases);
                    expectedGrandTotal += cases;
                }
            }
            Files.writeString(dataDir.resolve(String.format("%s_shift%02d.log", lineId, shift)), logText.toString());
        }
        ExpectedTally expected =
                new ExpectedTally(expectedGrandTotal, expectedHeldCases, expectedHeldRunNotes.size());
        expected.writeTo(dataDir);
        return expected;
    }

    private static void appendRecord(StringBuilder logText, String lineId, String runId, String runType, long cases) {
        logText.append(lineId).append(',').append(runId).append(',').append(runType).append(',').append(cases)
                .append('\n');
    }

    private void deleteExistingLogs() throws IOException {
        try (DirectoryStream<Path> logs = Files.newDirectoryStream(dataDir, "*.log")) {
            for (Path log : logs) {
                Files.delete(log);
            }
        }
    }
}
