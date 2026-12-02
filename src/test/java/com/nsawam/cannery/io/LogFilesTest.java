package com.nsawam.cannery.io;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LogFilesTest {

    @TempDir
    Path dataDir;

    @Test
    void listsOnlyLogFilesSortedByName() throws IOException {
        Files.writeString(dataDir.resolve("LINE_B_shift01.log"), "");
        Files.writeString(dataDir.resolve("LINE_A_shift02.log"), "");
        Files.writeString(dataDir.resolve("LINE_A_shift01.log"), "");
        Files.writeString(dataDir.resolve("EXPECTED.txt"), "");

        List<Path> logs = new LogFiles(dataDir).list();

        assertEquals(List.of(
                dataDir.resolve("LINE_A_shift01.log"),
                dataDir.resolve("LINE_A_shift02.log"),
                dataDir.resolve("LINE_B_shift01.log")), logs);
    }

    @Test
    void countsEveryReaderOpenedAndClosed() throws IOException {
        Path log = Files.writeString(dataDir.resolve("LINE_A_shift01.log"), "LINE_A,LINE_A-S1-1,STANDARD,50\n");
        LogFiles logFiles = new LogFiles(dataDir);

        try (BufferedReader reader = logFiles.open(log)) {
            assertEquals("LINE_A,LINE_A-S1-1,STANDARD,50", reader.readLine());
            assertEquals(1, logFiles.readersOpened());
            assertEquals(0, logFiles.readersClosed());
        }

        assertEquals(1, logFiles.readersClosed());
    }

    @Test
    void closingAReaderTwiceCountsItOnce() throws IOException {
        Path log = Files.writeString(dataDir.resolve("LINE_A_shift01.log"), "");
        LogFiles logFiles = new LogFiles(dataDir);
        BufferedReader reader = logFiles.open(log);

        reader.close();
        reader.close();

        assertEquals(1, logFiles.readersClosed());
    }

    @Test
    void doesNotCountAReaderForAFileThatCannotBeOpened() {
        LogFiles logFiles = new LogFiles(dataDir);

        assertThrows(NoSuchFileException.class, () -> logFiles.open(dataDir.resolve("missing.log")));

        assertEquals(0, logFiles.readersOpened());
    }

    @Test
    void resetSetsBothReaderCountsBackToZero() throws IOException {
        Path log = Files.writeString(dataDir.resolve("LINE_A_shift01.log"), "");
        LogFiles logFiles = new LogFiles(dataDir);
        logFiles.open(log).close();

        logFiles.resetReaderCounts();

        assertEquals(0, logFiles.readersOpened());
        assertEquals(0, logFiles.readersClosed());
    }
}
