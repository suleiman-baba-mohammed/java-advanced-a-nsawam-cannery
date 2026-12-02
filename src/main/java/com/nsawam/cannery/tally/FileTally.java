package com.nsawam.cannery.tally;

import com.nsawam.cannery.record.RecordLocation;
import java.util.Map;
import java.util.Set;

/**
 * What one shift log contributed: shippable cases per production line, quality-hold
 * cases, one note per held run for the morning shift, and where each run was recorded
 * so runs repeated in another log can be caught.
 *
 * <p>Immutable: the constructor keeps unmodifiable copies, so a result can be handed
 * from the worker thread that produced it to another thread without any locking.
 */
public record FileTally(
        Map<String, Long> shippableByLine,
        long heldCases,
        Set<String> heldRunNotes,
        Map<String, RecordLocation> runLocations) {

    public FileTally {
        shippableByLine = Map.copyOf(shippableByLine);
        heldRunNotes = Set.copyOf(heldRunNotes);
        runLocations = Map.copyOf(runLocations);
    }
}
