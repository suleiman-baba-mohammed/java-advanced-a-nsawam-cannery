package com.nsawam.cannery;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.nsawam.cannery.harness.SampleDataGenerator;
import com.nsawam.cannery.io.LogFiles;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.api.io.TempDir;

class TallyCommandLineTest {

    @TempDir
    Path dataDir;

    private final ByteArrayOutputStream out = new ByteArrayOutputStream();
    private final ByteArrayOutputStream err = new ByteArrayOutputStream();

    @Test
    void runPrintsTheReportAndExitsWithZero() throws Exception {
        new SampleDataGenerator(dataDir).generate();

        int exitCode = execute("run");

        assertEquals(TallyCommandLine.EXIT_OK, exitCode);
        assertEquals(List.of(
                "Shippable cases per line:",
                "  LINE_A: 272569",
                "  LINE_B: 275978",
                "  LINE_C: 273710",
                "Held cases: 73815 (740 held runs)",
                "Grand shippable total: 822257"), lines(out));
        assertEquals(List.of(), lines(err));
    }

    @Test
    void runIsTheDefaultCommand() throws Exception {
        new SampleDataGenerator(dataDir).generate();

        int exitCode = execute();

        assertEquals(TallyCommandLine.EXIT_OK, exitCode);
        assertEquals("Grand shippable total: 822257", lines(out).getLast());
    }

    @Test
    void refusedTallyPrintsNoReportAndOneErrorLineAndExitsWithOne() throws Exception {
        new SampleDataGenerator(dataDir).generate();
        Files.writeString(dataDir.resolve("LINE_A_shift01.log"), "LINE_A,LINE_A-S1-61,REWORK,500\n",
                StandardOpenOption.APPEND);

        int exitCode = execute("run");

        assertEquals(TallyCommandLine.EXIT_TALLY_FAILED, exitCode);
        assertEquals(List.of(), lines(out));
        assertEquals(List.of("Tally FAILED, no totals reported: "
                + "LINE_A_shift01.log line 61: unknown run type \"REWORK\""), lines(err));
    }

    @Test
    void copiedLogPrintsNoReportAndNamesTheRepeatedRun() throws Exception {
        new SampleDataGenerator(dataDir).generate();
        Files.copy(dataDir.resolve("LINE_A_shift01.log"), dataDir.resolve("LINE_A_shift01_copy.log"));

        int exitCode = execute("run");

        assertEquals(TallyCommandLine.EXIT_TALLY_FAILED, exitCode);
        assertEquals(List.of(), lines(out));
        assertEquals(List.of("Tally FAILED, no totals reported: run LINE_A-S1-1 appears twice: "
                + "LINE_A_shift01.log line 1 and LINE_A_shift01_copy.log line 1"), lines(err));
    }

    @Test
    void missingDataFolderPrintsNoReportAndExitsWithOne() throws Exception {
        Path missing = dataDir.resolve("no-such-folder");

        TallyCommandLine commandLine = new TallyCommandLine(new LogFiles(missing), stream(out), stream(err));

        int exitCode = commandLine.execute(new String[] {"run"});

        assertEquals(TallyCommandLine.EXIT_TALLY_FAILED, exitCode);
        assertEquals(List.of(), lines(out));
        assertEquals(1, lines(err).size());
    }

    @ParameterizedTest
    @CsvSource({
        "abc, 16, runs must be a whole number above zero but was \"abc\"",
        "0, 16, runs must be a whole number above zero but was \"0\"",
        "5, 0, threads must be a whole number above zero but was \"0\"",
        "5, -2, threads must be a whole number above zero but was \"-2\""
    })
    void stressRejectsArgumentsThatAreNotWholeNumbersAboveZero(String runs, String threads, String problem)
            throws Exception {
        new SampleDataGenerator(dataDir).generate();

        int exitCode = execute("stress", runs, threads);

        assertEquals(TallyCommandLine.EXIT_BAD_ARGUMENTS, exitCode);
        assertEquals(List.of(), lines(out));
        assertEquals(List.of("Usage: stress [runs] [threads]; " + problem), lines(err));
    }

    @Test
    void generateWritesTheSampleDataAndReportsItsAnswer() throws Exception {
        int exitCode = execute("generate");

        assertEquals(TallyCommandLine.EXIT_OK, exitCode);
        assertEquals(List.of("Generated 150 files. Expected: grand total 822257, held cases 73815, "
                + "740 held-run notes."), lines(out));
    }

    private int execute(String... args) throws IOException, InterruptedException {
        return new TallyCommandLine(new LogFiles(dataDir), stream(out), stream(err)).execute(args);
    }

    private static PrintStream stream(ByteArrayOutputStream target) {
        return new PrintStream(target, true, StandardCharsets.UTF_8);
    }

    private static List<String> lines(ByteArrayOutputStream captured) {
        return captured.toString(StandardCharsets.UTF_8).lines().toList();
    }
}
