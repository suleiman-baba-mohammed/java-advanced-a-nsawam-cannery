package com.nsawam.cannery.tally;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.nsawam.cannery.record.RecordLocation;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class DailyTallyTest {

    private static final Path ORIGINAL = Path.of("LINE_A_shift01.log");
    private static final Path COPY = Path.of("LINE_A_shift01_copy.log");

    @Test
    void addsUpShippableCasesPerLineAcrossLogs() {
        DailyTally day = DailyTally.combine(List.of(
                new FileTally(Map.of("LINE_A", 100L), 0, Set.of(), Map.of()),
                new FileTally(Map.of("LINE_A", 60L, "LINE_B", 75L), 0, Set.of(), Map.of())));

        assertEquals(Map.of("LINE_A", 160L, "LINE_B", 75L), day.shippableByLine());
        assertEquals(235, day.grandShippableTotal());
    }

    @Test
    void addsUpHeldCasesAndKeepsEveryHeldRunNote() {
        DailyTally day = DailyTally.combine(List.of(
                new FileTally(Map.of(), 40, Set.of("Held: 40 cases on LINE_A, run LINE_A-S1-2"), Map.of()),
                new FileTally(Map.of(), 55, Set.of("Held: 55 cases on LINE_B, run LINE_B-S1-4"), Map.of())));

        assertEquals(95, day.heldCases());
        assertEquals(2, day.heldRunCount());
    }

    @Test
    void rejectsARunThatAppearsInTwoLogs() {
        RecordLocation inOriginal = new RecordLocation(ORIGINAL, 1);
        RecordLocation inCopy = new RecordLocation(COPY, 1);

        DuplicateRunException error = assertThrows(DuplicateRunException.class, () -> DailyTally.combine(List.of(
                new FileTally(Map.of("LINE_A", 100L), 0, Set.of(), Map.of("LINE_A-S1-1", inOriginal)),
                new FileTally(Map.of("LINE_A", 100L), 0, Set.of(), Map.of("LINE_A-S1-1", inCopy)))));

        assertEquals("LINE_A-S1-1", error.runId());
        assertEquals(inOriginal, error.firstSeen());
        assertEquals(inCopy, error.seenAgain());
    }

    @Test
    void reportsTheEarliestRepeatedLineWhenSeveralRunsRepeat() {
        Map<String, RecordLocation> originalRuns = Map.of(
                "LINE_A-S1-1", new RecordLocation(ORIGINAL, 1),
                "LINE_A-S1-2", new RecordLocation(ORIGINAL, 2),
                "LINE_A-S1-3", new RecordLocation(ORIGINAL, 3));
        Map<String, RecordLocation> copyRuns = Map.of(
                "LINE_A-S1-1", new RecordLocation(COPY, 1),
                "LINE_A-S1-2", new RecordLocation(COPY, 2),
                "LINE_A-S1-3", new RecordLocation(COPY, 3));

        DuplicateRunException error = assertThrows(DuplicateRunException.class, () -> DailyTally.combine(List.of(
                new FileTally(Map.of(), 0, Set.of(), originalRuns),
                new FileTally(Map.of(), 0, Set.of(), copyRuns))));

        assertEquals("LINE_A-S1-1", error.runId());
    }

    @Test
    void combiningNoLogsGivesZeroTotals() {
        DailyTally day = DailyTally.combine(List.of());

        assertEquals(0, day.grandShippableTotal());
        assertEquals(0, day.heldCases());
        assertEquals(0, day.heldRunCount());
    }
}
