package com.nsawam.cannery.tally;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class DailyTallyTest {

    @Test
    void addsUpShippableCasesPerLineAcrossLogs() {
        DailyTally day = DailyTally.combine(List.of(
                new FileTally(Map.of("LINE_A", 100L), 0, Set.of()),
                new FileTally(Map.of("LINE_A", 60L, "LINE_B", 75L), 0, Set.of())));

        assertEquals(Map.of("LINE_A", 160L, "LINE_B", 75L), day.shippableByLine());
        assertEquals(235, day.grandShippableTotal());
    }

    @Test
    void addsUpHeldCasesAndKeepsEachDistinctNoteOnce() {
        String note = "Held: 40 cases on LINE_A, run LINE_A-S1-2";
        DailyTally day = DailyTally.combine(List.of(
                new FileTally(Map.of(), 40, Set.of(note)),
                new FileTally(Map.of(), 55, Set.of(note, "Held: 55 cases on LINE_B, run LINE_B-S1-4"))));

        assertEquals(95, day.heldCases());
        assertEquals(2, day.heldRunCount());
    }

    @Test
    void combiningNoLogsGivesZeroTotals() {
        DailyTally day = DailyTally.combine(List.of());

        assertEquals(0, day.grandShippableTotal());
        assertEquals(0, day.heldCases());
        assertEquals(0, day.heldRunCount());
    }
}
