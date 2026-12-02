package com.nsawam.cannery.tally;

import com.nsawam.cannery.io.LogFiles;
import com.nsawam.cannery.record.ProductionRecord;
import com.nsawam.cannery.record.QualityHoldRun;
import com.nsawam.cannery.record.RecordLocation;
import com.nsawam.cannery.record.RecordParser;
import com.nsawam.cannery.record.StandardRun;
import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Counts a single shift log. Everything it adds up lives in local variables, so any
 * number of threads can count different logs at the same time without sharing state.
 */
public final class ShiftLogCounter implements LogCounter {

    private final LogFiles logFiles;

    public ShiftLogCounter(LogFiles logFiles) {
        this.logFiles = Objects.requireNonNull(logFiles, "logFiles");
    }

    /**
     * Reads every line of the log and returns its totals.
     *
     * @throws com.nsawam.cannery.record.MalformedRecordException if a line is malformed
     * @throws com.nsawam.cannery.record.UnknownRunTypeException if a line has an unknown run type
     * @throws DuplicateRunException if the same run appears twice in the log
     */
    @Override
    public FileTally count(Path log) throws IOException {
        Map<String, Long> shippableByLine = new HashMap<>();
        long heldCases = 0;
        Set<String> heldRunNotes = new HashSet<>();
        RunRegister runs = new RunRegister();
        try (BufferedReader reader = logFiles.open(log)) {
            String text;
            int lineNumber = 0;
            while ((text = reader.readLine()) != null) {
                lineNumber++;
                RecordLocation location = new RecordLocation(log, lineNumber);
                ProductionRecord record = RecordParser.parse(location, text);
                runs.record(record.runId(), location);
                switch (record) {
                    case StandardRun run -> shippableByLine.merge(run.productionLine(), run.cases(), Long::sum);
                    case QualityHoldRun run -> {
                        heldCases += run.cases();
                        heldRunNotes.add(heldRunNote(run));
                    }
                }
            }
        }
        return new FileTally(shippableByLine, heldCases, heldRunNotes, runs.locations());
    }

    private static String heldRunNote(QualityHoldRun run) {
        return "Held: " + run.cases() + " cases on " + run.productionLine() + ", run " + run.runId();
    }
}
