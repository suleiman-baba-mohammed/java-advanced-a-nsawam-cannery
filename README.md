# Nsawam Cannery: Nightly Production Tally

The night job that reads the day's shift logs, one file per production line per shift,
and totals the shippable cases each line produced, with quality-hold cases counted
apart.

## What this is

The original job was unreliable under load: the totals were sometimes wrong, now and
then it crashed, and it leaked open files the longer it ran. This version fixes those
defects. On correct data it prints the same report as the original, and it gave the
right answer in every stress run at 1, 2, 8 and 16 threads. When a log cannot be
trusted, it stops instead of printing wrong totals.

## Running it

You need JDK 21 or later and Maven 3.9 or later. JUnit 5 is the only dependency, used
for tests. Sample data is already in `data/`. Run every command from the project root.

```bash
# compile and run the tests
mvn package

# run the job once and print the line totals
java -cp target/classes com.nsawam.cannery.Main run

# check the job under load: runs it many times and compares each result
# with the known correct answer (default 200 runs on 16 threads)
java -cp target/classes com.nsawam.cannery.Main stress
java -cp target/classes com.nsawam.cannery.Main stress 500 8     # runs, then threads

# regenerate the sample data (optional; rewrites data/ and the expected answer)
java -cp target/classes com.nsawam.cannery.Main generate
```

### When the tally cannot be trusted

If any log cannot be counted (an unreadable file, a malformed line, an unknown run
type, the same run appearing twice, or workers running past the time limit), `run`
prints no report. It writes one line to standard error and exits with code 1, so a
scheduler can raise an alert. For example:

```
Tally FAILED, no totals reported: LINE_A_shift01.log line 61: unknown run type "REWORK"
Tally FAILED, no totals reported: run LINE_A-S1-1 appears twice: LINE_A_shift01.log line 1 and LINE_A_shift01_copy.log line 1
```

The second one usually means a shift log was copied or sent twice. Remove the extra
copy and run the job again.

A successful run prints the report to standard output and exits with code 0.

### Running the original for comparison

The original single-file program is kept in the git history at commit `559425b`. To
run it next to the fixed job, check it out into a separate folder:

```bash
git worktree add ../nsawam-original 559425b
cd ../nsawam-original
javac -d out src/main/java/BatchTally.java
java -cp out BatchTally stress 200 16
```

Remove the folder afterwards with `git worktree remove ../nsawam-original`.

## Project layout

| Package | Contents |
|---|---|
| `com.nsawam.cannery` | `Main` and `TallyCommandLine` (commands and exit codes), and `BatchTally` (runs one counting task per log and combines the results) |
| `com.nsawam.cannery.tally` | `ShiftLogCounter` counts one log into an immutable `FileTally`; `DailyTally` combines them; `RunRegister` refuses a run seen twice |
| `com.nsawam.cannery.report` | `TallyReport`: prints the totals for the morning shift |
| `com.nsawam.cannery.record` | The kinds of production run (a sealed type), the parser that reads them from log lines, and its errors |
| `com.nsawam.cannery.exception` | `TallyException`, the base of every reason the tally refuses to report |
| `com.nsawam.cannery.io` | `LogFiles`: lists and opens the shift logs, counting readers opened and closed |
| `com.nsawam.cannery.harness` | The stress harness, the sample data generator and the expected answer |

## Documents

| Document | What it covers |
|---|---|
| [DIAGNOSIS.md](DIAGNOSIS.md) | What was wrong with the original, why the failures were intermittent, and the risk of each defect to the cannery. Written before any code change. |
| [DESIGN.md](DESIGN.md) | The design decisions and the alternatives, how a rework run can be added safely, and the one improvement beyond the brief (duplicate-run detection). |
| [docs/evidence/](docs/evidence/) | Stress-harness and probe output before and after the fixes, with the command, code commit and date of each run. |
| [AI-USE-LOG.md](AI-USE-LOG.md) | How AI was used on this work, and what was checked, kept or rejected. |
