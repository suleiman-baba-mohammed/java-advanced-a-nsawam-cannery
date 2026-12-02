package com.nsawam.cannery;

import com.nsawam.cannery.io.LogFiles;

/** Command-line entry point. See {@link TallyCommandLine} for the commands. */
public final class Main {

    private Main() {
    }

    public static void main(String[] args) throws Exception {
        TallyCommandLine commandLine =
                new TallyCommandLine(new LogFiles(LogFiles.DEFAULT_DATA_DIR), System.out, System.err);
        System.exit(commandLine.execute(args));
    }
}
