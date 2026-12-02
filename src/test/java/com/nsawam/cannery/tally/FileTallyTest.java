package com.nsawam.cannery.tally;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.nsawam.cannery.record.RecordLocation;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class FileTallyTest {

    private static final RecordLocation LINE_2 = new RecordLocation(Path.of("LINE_A_shift01.log"), 2);

    @Test
    void keepsItsOwnCopyOfTheCollectionsItWasGiven() {
        Map<String, Long> shippable = new HashMap<>(Map.of("LINE_A", 100L));
        Set<String> notes = new HashSet<>(Set.of("Held: 40 cases on LINE_A, run LINE_A-S1-2"));
        Map<String, RecordLocation> runs = new HashMap<>(Map.of("LINE_A-S1-2", LINE_2));
        FileTally tally = new FileTally(shippable, 40, notes, runs);

        shippable.put("LINE_B", 75L);
        notes.clear();
        runs.clear();

        assertEquals(Map.of("LINE_A", 100L), tally.shippableByLine());
        assertEquals(1, tally.heldRunNotes().size());
        assertEquals(Map.of("LINE_A-S1-2", LINE_2), tally.runLocations());
    }

    @Test
    void cannotBeChangedThroughItsAccessors() {
        FileTally tally = new FileTally(Map.of("LINE_A", 100L), 0, Set.of(), Map.of());

        assertThrows(UnsupportedOperationException.class, () -> tally.shippableByLine().put("LINE_B", 1L));
        assertThrows(UnsupportedOperationException.class, () -> tally.heldRunNotes().add("note"));
        assertThrows(UnsupportedOperationException.class, () -> tally.runLocations().put("LINE_A-S1-1", LINE_2));
    }
}
