package com.nsawam.cannery.harness;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.nsawam.cannery.io.LogFiles;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SampleDataGeneratorTest {

    private static final Path COMMITTED_DATA_DIR = LogFiles.DEFAULT_DATA_DIR;

    @TempDir
    Path dataDir;

    @Test
    void producesTheCommittedSampleAnswer() throws IOException {
        ExpectedTally expected = new SampleDataGenerator(dataDir).generate();

        assertEquals(new ExpectedTally(822_257, 73_815, 740), expected);
        assertEquals(expected, ExpectedTally.readFrom(dataDir));
    }

    @Test
    void producesTheSameLogsAsTheCommittedSampleData() throws IOException {
        new SampleDataGenerator(dataDir).generate();

        List<Path> generated = new LogFiles(dataDir).list();
        assertEquals(SampleDataGenerator.FILES, generated.size());
        for (Path log : generated) {
            Path committed = COMMITTED_DATA_DIR.resolve(log.getFileName());
            assertEquals(Files.readAllLines(committed), Files.readAllLines(log), "contents of " + log.getFileName());
        }
    }

    @Test
    void replacesExistingLogsInsteadOfAddingToThem() throws IOException {
        Files.writeString(dataDir.resolve("LINE_Z_shift99.log"), "left over from an old run\n");

        new SampleDataGenerator(dataDir).generate();

        assertEquals(SampleDataGenerator.FILES, new LogFiles(dataDir).list().size());
    }
}
