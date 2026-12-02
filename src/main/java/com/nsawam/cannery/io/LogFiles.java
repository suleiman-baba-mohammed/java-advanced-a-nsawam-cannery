package com.nsawam.cannery.io;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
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

    /**
     * Opens a shift log for reading as UTF-8. The caller must close the reader, ideally
     * with try-with-resources. A reader is counted as opened only once the file is open.
     */
    public BufferedReader open(Path log) throws IOException {
        Reader file = new InputStreamReader(Files.newInputStream(log), StandardCharsets.UTF_8);
        readersOpened.incrementAndGet();
        return new CountedReader(file);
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

    /** A reader that records its own closing in the folder's closed count. */
    private final class CountedReader extends BufferedReader {

        private boolean closed;

        CountedReader(Reader file) {
            super(file);
        }

        @Override
        public void close() throws IOException {
            if (!closed) {
                closed = true;
                readersClosed.incrementAndGet();
            }
            super.close();
        }
    }
}
