package com.nsawam.cannery.tally;

import java.io.IOException;
import java.nio.file.Path;

/** Counts one shift log. Implementations must not share mutable state between calls. */
@FunctionalInterface
public interface LogCounter {

    FileTally count(Path log) throws IOException;
}
