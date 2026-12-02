package com.nsawam.cannery.exception;

import java.nio.file.Path;
import java.util.Objects;

/**
 * A shift log could not be counted for a reason other than its content, such as the
 * file being unreadable. The original failure is kept as the cause.
 */
public final class LogFileException extends TallyException {

    private final Path file;

    public LogFileException(Path file, Throwable cause) {
        super("could not count " + Objects.requireNonNull(file, "file").getFileName() + ": "
                + Objects.requireNonNull(cause, "cause"), cause);
        this.file = file;
    }

    public Path file() {
        return file;
    }
}
