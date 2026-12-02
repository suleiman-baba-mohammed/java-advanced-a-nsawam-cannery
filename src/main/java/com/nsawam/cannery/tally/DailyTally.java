package com.nsawam.cannery.tally;

import com.nsawam.cannery.record.RecordLocation;
import java.util.Comparator;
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
     * Adds up the per-log results, after checking that no run was recorded in more than
     * one log. Logs are checked in the order given, and each log's runs in line order, so
     * the same folder always reports the same duplicate.
     *
     * @throws DuplicateRunException if a run appears in two logs
     */
    public static DailyTally combine(List<FileTally> fileTallies) {
        Map<String, Long> shippableByLine = new HashMap<>();
        long heldCases = 0;
        Set<String> heldRunNotes = new HashSet<>();
        RunRegister runs = new RunRegister();
        for (FileTally fileTally : fileTallies) {
            recordRunsInLineOrder(fileTally, runs);
            fileTally.shippableByLine().forEach((line, cases) -> shippableByLine.merge(line, cases, Long::sum));
            heldCases += fileTally.heldCases();
            heldRunNotes.addAll(fileTally.heldRunNotes());
        }
        return new DailyTally(shippableByLine, heldCases, heldRunNotes);
    }

    private static void recordRunsInLineOrder(FileTally fileTally, RunRegister runs) {
        fileTally.runLocations().entrySet().stream()
                .sorted(Map.Entry.comparingByValue(Comparator.comparingInt(RecordLocation::lineNumber)))
                .forEach(run -> runs.record(run.getKey(), run.getValue()));
    }

    public long grandShippableTotal() {
        return shippableByLine.values().stream().mapToLong(Long::longValue).sum();
    }

    public int heldRunCount() {
        return heldRunNotes.size();
    }
}
