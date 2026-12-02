package com.nsawam.cannery.report;

import com.nsawam.cannery.tally.DailyTally;
import java.io.PrintStream;
import java.util.Objects;
import java.util.TreeMap;

/**
 * Prints the night's totals for the morning shift, in the same format the job has
 * always used: each production line in name order, then held cases, then the grand
 * shippable total.
 */
public final class TallyReport {

    private final PrintStream out;

    public TallyReport(PrintStream out) {
        this.out = Objects.requireNonNull(out, "out");
    }

    public void print(DailyTally tally) {
        out.println("Shippable cases per line:");
        new TreeMap<>(tally.shippableByLine()).forEach(
                (productionLine, cases) -> out.println("  " + productionLine + ": " + cases));
        out.println("Held cases: " + tally.heldCases() + " (" + tally.heldRunCount() + " held runs)");
        out.println("Grand shippable total: " + tally.grandShippableTotal());
    }
}
