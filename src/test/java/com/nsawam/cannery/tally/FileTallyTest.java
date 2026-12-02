package com.nsawam.cannery.tally;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class FileTallyTest {

    @Test
    void keepsItsOwnCopyOfTheCollectionsItWasGiven() {
        Map<String, Long> shippable = new HashMap<>(Map.of("LINE_A", 100L));
        Set<String> notes = new HashSet<>(Set.of("Held: 40 cases on LINE_A, run LINE_A-S1-2"));
        FileTally tally = new FileTally(shippable, 40, notes);

        shippable.put("LINE_B", 75L);
        notes.clear();

        assertEquals(Map.of("LINE_A", 100L), tally.shippableByLine());
        assertEquals(1, tally.heldRunNotes().size());
    }

    @Test
    void cannotBeChangedThroughItsAccessors() {
        FileTally tally = new FileTally(Map.of("LINE_A", 100L), 0, Set.of());

        assertThrows(UnsupportedOperationException.class, () -> tally.shippableByLine().put("LINE_B", 1L));
        assertThrows(UnsupportedOperationException.class, () -> tally.heldRunNotes().add("note"));
    }
}
