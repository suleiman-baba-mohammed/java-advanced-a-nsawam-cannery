package com.nsawam.cannery.io;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * The folder of shift logs, one file per production line per shift.
 *
 * <p>Every reader it opens is counted, and so is every reader that gets closed, so the
 * stress harness can show whether file handles are being leaked.
 */
public final class LogFiles {

    public static final Path DEFAULT_DATA_DIR = Path.of("data");

    private static final String LOG_FILE_PATTERN = "*.log";

    private final Path dataDir;
    private final AtomicInteger readersOpened = new AtomicInteger();
    private final AtomicInteger readersClosed = new AtomicInteger();

    public LogFiles(Path dataDir) {
        this.dataDir = Objects.requireNonNull(dataDir, "dataDir");
    }

    public Path dataDir() {
        return dataDir;
    }

    /** Returns every shift log in the folder, sorted by file name. */
    public List<Path> list() throws IOException {
        List<Path> logs = new ArrayList<>();
        try (DirectoryStream<Path> entries = Files.newDirectoryStream(dataDir, LOG_FILE_PATTERN)) {
            for (Path log : entries) {
                logs.add(log);
            }
        }
        logs.sort(Comparator.naturalOrder());
        return logs;
    }

    /** Opens a shift log for reading. The caller is responsible for closing it. */
    public BufferedReader open(Path log) throws IOException {
        readersOpened.incrementAndGet();
        return new BufferedReader(new FileReader(log.toFile())) {
            @Override
            public void close() throws IOException {
                readersClosed.incrementAndGet();
                super.close();
            }
        };
    }

    public int readersOpened() {
        return readersOpened.get();
    }

    public int readersClosed() {
        return readersClosed.get();
    }

    public void resetReaderCounts() {
        readersOpened.set(0);
        readersClosed.set(0);
    }
}
