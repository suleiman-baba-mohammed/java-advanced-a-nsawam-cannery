package com.nsawam.cannery.harness;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * The known correct answer for a set of sample logs, stored in the data folder as
 * {@code EXPECTED.txt} in the form {@code grandTotal,heldCases,heldRunCount}.
 */
public record ExpectedTally(long grandTotal, long heldCases, int heldRunCount) {

    static final String FILE_NAME = "EXPECTED.txt";

    private static final String SEPARATOR = ",";
    private static final int FIELD_COUNT = 3;

    public static ExpectedTally readFrom(Path dataDir) throws IOException {
        Path file = dataDir.resolve(FILE_NAME);
        String[] fields = Files.readString(file).trim().split(SEPARATOR);
        if (fields.length != FIELD_COUNT) {
            throw new IllegalStateException(file + " should hold " + FIELD_COUNT
                    + " comma-separated values but holds " + fields.length);
        }
        return new ExpectedTally(
                Long.parseLong(fields[0]), Long.parseLong(fields[1]), Integer.parseInt(fields[2]));
    }

    public void writeTo(Path dataDir) throws IOException {
        Files.writeString(dataDir.resolve(FILE_NAME),
                grandTotal + SEPARATOR + heldCases + SEPARATOR + heldRunCount + "\n");
    }

    public boolean matches(long actualGrandTotal, long actualHeldCases, int actualHeldRunCount) {
        return actualGrandTotal == grandTotal
                && actualHeldCases == heldCases
                && actualHeldRunCount == heldRunCount;
    }
}
