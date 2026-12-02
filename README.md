# Nsawam Cannery: Nightly Production Tally

Starter repository for the **Java Advanced** applied lab. Read the lab brief
alongside this repository; it explains the business, what you must deliver, and how
your work is assessed.

## What this is

This is the night job that reads the day's shift logs, one file per production line per shift, and totals the shippable cases each line produced, with quality-hold cases counted apart. It passes casual use, but under load it is unreliable: the totals are
sometimes wrong, now and then it crashes, and it leaks resources the longer it runs.
Your job is to work out why, fix it properly, and prove it is fixed, without changing
what it reports.

## Running it

You need JDK 21 or later and Maven 3.9 or later. JUnit 5 is the only dependency, used
for tests. Sample data is already in `data/`. Run every command from the project root.

```bash
# compile and run the tests
mvn package

# run the job once and print the line totals
java -cp target/classes com.nsawam.cannery.Main run

# reproduce the failures: runs the job many times and compares each result
# with the known correct answer (default 200 runs on 16 threads)
java -cp target/classes com.nsawam.cannery.Main stress
java -cp target/classes com.nsawam.cannery.Main stress 500 8     # runs, then threads

# regenerate the sample data (optional; rewrites data/ and the expected answer)
java -cp target/classes com.nsawam.cannery.Main generate
```

### When the tally cannot be trusted

If any log cannot be counted (an unreadable file, a malformed line, an unknown run
type, or workers running past the time limit), `run` prints no report. It writes one
line to standard error and exits with code 1, so a scheduler can raise an alert:

```
Tally FAILED, no totals reported: LINE_A_shift01.log line 61: unknown run type "REWORK"
```

A successful run prints the report to standard output and exits with code 0.

## Project layout

| Package | Contents |
|---|---|
| `com.nsawam.cannery` | `Main` and `TallyCommandLine` (commands and exit codes), and `BatchTally` (runs one counting task per log and combines the results) |
| `com.nsawam.cannery.tally` | `ShiftLogCounter` counts one log into an immutable `FileTally`; `DailyTally` combines them |
| `com.nsawam.cannery.report` | `TallyReport`: prints the totals for the morning shift |
| `com.nsawam.cannery.record` | The kinds of production run (a sealed type), the parser that reads them from log lines, and its errors |
| `com.nsawam.cannery.exception` | `TallyException`, the base of every reason the tally refuses to report |
| `com.nsawam.cannery.io` | `LogFiles`: lists and opens the shift logs, counting readers opened and closed |
| `com.nsawam.cannery.harness` | The stress harness, the sample data generator and the expected answer |

Run `stress` first, before changing anything. It is your evidence: note how many runs
come out wrong, how many had a worker thread crash, and the count of log readers opened
and closed. Run it again after each fix.

## What to hand in

See the lab brief: DIAGNOSIS.md, committed before your first code change and using the
stress results as evidence; a corrected version that is right under load, with before and
after stress results; a short design rationale; and one improvement. You will talk
through your work in a live review.
