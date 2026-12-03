package com.nsawam.cannery.record;

import java.util.List;

/**
 * Turns one shift log line, {@code line,runId,type,cases}, into a {@link ProductionRecord}.
 *
 * <p>Anything that does not match that shape exactly is rejected with an exception that
 * names the file and line, rather than being guessed at or skipped.
 */
public final class RecordParser {

    private static final String FIELD_SEPARATOR = ",";
    private static final List<String> FIELD_NAMES = List.of("production line", "run id", "run type", "cases");
    private static final int FIELD_COUNT = FIELD_NAMES.size();
    private static final int KEEP_EMPTY_TRAILING_FIELDS = -1;

    private RecordParser() {
    }

    public static ProductionRecord parse(RecordLocation location, String text) {
        String[] fields = text.split(FIELD_SEPARATOR, KEEP_EMPTY_TRAILING_FIELDS);
        if (fields.length != FIELD_COUNT) {
            throw new MalformedRecordException(location,
                    "expected " + FIELD_COUNT + " fields but found " + fields.length);
        }
        for (int index = 0; index < FIELD_COUNT; index++) {
            rejectSurroundingWhitespace(location, fields[index], FIELD_NAMES.get(index));
        }
        String productionLine = requireNotBlank(location, fields[0], "production line");
        String runId = requireNotBlank(location, fields[1], "run id");
        String runType = fields[2];
        long cases = parseCases(location, fields[3]);
        return switch (runType) {
            case "STANDARD" -> new StandardRun(productionLine, runId, cases);
            case "QUALITY_HOLD" -> new QualityHoldRun(productionLine, runId, cases);
            default -> throw new UnknownRunTypeException(location, runType);
        };
    }

    /**
     * Rejects a field such as {@code " LINE_A"}: it looks the same as {@code "LINE_A"} on
     * screen but is a different string, so it would be totalled as a separate production
     * line or slip past duplicate-run detection. A blank field is left to the checks that
     * follow, which report it as blank.
     */
    private static void rejectSurroundingWhitespace(RecordLocation location, String value, String fieldName) {
        if (!value.isBlank() && !value.equals(value.strip())) {
            throw new MalformedRecordException(location,
                    fieldName + " has whitespace at the start or end: \"" + value + "\"");
        }
    }

    private static String requireNotBlank(RecordLocation location, String value, String fieldName) {
        if (value.isBlank()) {
            throw new MalformedRecordException(location, fieldName + " is blank");
        }
        return value;
    }

    private static long parseCases(RecordLocation location, String value) {
        long cases;
        try {
            cases = Long.parseLong(value);
        } catch (NumberFormatException notANumber) {
            throw new MalformedRecordException(location, "cases is not a whole number: \"" + value + "\"");
        }
        if (cases < 0) {
            throw new MalformedRecordException(location, "cases cannot be negative: " + cases);
        }
        return cases;
    }
}
