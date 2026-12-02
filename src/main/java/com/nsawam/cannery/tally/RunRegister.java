package com.nsawam.cannery.tally;

import com.nsawam.cannery.record.RecordLocation;
import java.util.HashMap;
import java.util.Map;

/**
 * Remembers where each run was recorded and refuses a run id it has already seen.
 *
 * <p>Not thread-safe: each register belongs to the one thread that fills it, either a
 * worker counting a single log or the main thread combining the results.
 */
final class RunRegister {

    private final Map<String, RecordLocation> locationByRunId = new HashMap<>();

    /** @throws DuplicateRunException if this run id was already recorded */
    void record(String runId, RecordLocation location) {
        RecordLocation firstSeen = locationByRunId.putIfAbsent(runId, location);
        if (firstSeen != null) {
            throw new DuplicateRunException(runId, firstSeen, location);
        }
    }

    Map<String, RecordLocation> locations() {
        return Map.copyOf(locationByRunId);
    }
}
