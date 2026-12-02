package com.nsawam.cannery.harness;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.nsawam.cannery.io.LogFiles;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StressHarnessTest {

    private static final int RUNS = 3;
    private static final int THREADS = 4;

    @TempDir
    Path dataDir;

    private final ByteArrayOutputStream captured = new ByteArrayOutputStream();

    @BeforeEach
    void generateSampleData() throws IOException {
        new SampleDataGenerator(dataDir).generate();
    }

    @Test
    void reportsEveryRunCorrectOnGoodData() throws Exception {
        harness().run(RUNS, THREADS);

        List<String> lines = output();
        assertEquals(List.of(
                "--- 3 runs on 4 threads: 0 wrong, 0 with a crashed worker, 0 failed loudly, 3 correct",
                "--- log readers opened: 450, closed: 450"), lines);
    }

    @Test
    void countsRunsThatRefuseToReportAsFailedLoudly() throws Exception {
        Files.writeString(dataDir.resolve("LINE_A_shift01.log"), "LINE_A,LINE_A-S1-61,REWORK,500\n",
                StandardOpenOption.APPEND);

        harness().run(RUNS, THREADS);

        List<String> lines = output();
        assertTrue(lines.get(0).startsWith("run 0: failed loudly: LINE_A_shift01.log line 61: unknown run type"),
                lines.get(0));
        assertEquals("--- 3 runs on 4 threads: 0 wrong, 0 with a crashed worker, 3 failed loudly, 0 correct",
                lines.get(RUNS));
    }

    @Test
    void restoresTheUncaughtExceptionHandlerItReplaced() throws Exception {
        Thread.UncaughtExceptionHandler before = Thread.getDefaultUncaughtExceptionHandler();

        harness().run(1, THREADS);

        assertSame(before, Thread.getDefaultUncaughtExceptionHandler());
    }

    private StressHarness harness() {
        return new StressHarness(new LogFiles(dataDir), new PrintStream(captured, true, StandardCharsets.UTF_8));
    }

    private List<String> output() {
        return captured.toString(StandardCharsets.UTF_8).lines().toList();
    }
}
