package com.nsawam.cannery.tally;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The night's totals across every shift log: shippable cases per production line,
 * quality-hold cases, and the held-run notes for the morning shift.
 *
 * <p>Immutable, and built by {@link #combine} on a single thread once every log has
 * been counted, so no two threads ever add into the same totals.
 */
public record DailyTally(Map<String, Long> shippableByLine, long heldCases, Set<String> heldRunNotes) {

    public DailyTally {
        shippableByLine = Map.copyOf(shippableByLine);
        heldRunNotes = Set.copyOf(heldRunNotes);
    }

    /**
     * Adds up the per-log results. Held-run notes are merged as a set, so the same note
     * appearing in two logs is listed once, as in the original program.
     */
    public static DailyTally combine(List<FileTally> fileTallies) {
        Map<String, Long> shippableByLine = new HashMap<>();
        long heldCases = 0;
        Set<String> heldRunNotes = new HashSet<>();
        for (FileTally fileTally : fileTallies) {
            fileTally.shippableByLine().forEach((line, cases) -> shippableByLine.merge(line, cases, Long::sum));
            heldCases += fileTally.heldCases();
            heldRunNotes.addAll(fileTally.heldRunNotes());
        }
        return new DailyTally(shippableByLine, heldCases, heldRunNotes);
    }

    public long grandShippableTotal() {
        return shippableByLine.values().stream().mapToLong(Long::longValue).sum();
    }

    public int heldRunCount() {
        return heldRunNotes.size();
    }
}
