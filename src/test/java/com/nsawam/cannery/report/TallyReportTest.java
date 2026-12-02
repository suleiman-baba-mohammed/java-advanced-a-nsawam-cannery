package com.nsawam.cannery.report;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.nsawam.cannery.tally.DailyTally;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class TallyReportTest {

    @Test
    void listsLinesInNameOrderThenHeldCasesThenGrandTotal() {
        DailyTally tally = new DailyTally(
                Map.of("LINE_C", 30L, "LINE_A", 100L, "LINE_B", 75L),
                95,
                Set.of("Held: 40 cases on LINE_A, run LINE_A-S1-2", "Held: 55 cases on LINE_B, run LINE_B-S1-4"));

        assertEquals(List.of(
                "Shippable cases per line:",
                "  LINE_A: 100",
                "  LINE_B: 75",
                "  LINE_C: 30",
                "Held cases: 95 (2 held runs)",
                "Grand shippable total: 205"), printed(tally));
    }

    @Test
    void printsZeroTotalsWhenThereWasNoProduction() {
        DailyTally tally = new DailyTally(Map.of(), 0, Set.of());

        assertEquals(List.of(
                "Shippable cases per line:",
                "Held cases: 0 (0 held runs)",
                "Grand shippable total: 0"), printed(tally));
    }

    private static List<String> printed(DailyTally tally) {
        ByteArrayOutputStream captured = new ByteArrayOutputStream();
        new TallyReport(new PrintStream(captured, true, StandardCharsets.UTF_8)).print(tally);
        return captured.toString(StandardCharsets.UTF_8).lines().toList();
    }
}
