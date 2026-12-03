# Design notes: Nsawam Cannery nightly tally

What was wrong is in [DIAGNOSIS.md](DIAGNOSIS.md). This file explains how it was fixed,
which approach was chosen over which alternative and why, how a rework run can be added
safely, and the one improvement beyond the brief. Evidence is in
[docs/evidence/](docs/evidence/).

## 1. The approach in one paragraph

Every log is counted on a worker thread into its **own** result, an immutable
`FileTally`. The worker hands that result back through a `Future`. Only the main thread,
after every worker has finished, adds the results together into a `DailyTally`. No two
threads ever write to the same object, so there is nothing left to race on. If any log
cannot be counted, or the workers run past the time limit, the job prints no report and
exits with code 1.

## 2. Key decisions

### 2.1 Each log returns its own result, instead of making the shared tallies thread-safe

Defect 1 was sixteen threads writing to one `HashMap`, one `long` and one `ArrayList`.
There were three ways to fix it:

| Option | Correct? | Why not chosen |
|---|---|---|
| `synchronized` around every update | Yes | Only one thread can count at a time, so the pool does nothing useful. This is the "serialise everything" fix the brief rules out. |
| `ConcurrentHashMap.merge`, `AtomicLong`/`LongAdder`, a concurrent set for the notes | Yes, if every field is done right | Every shared field has to be made thread-safe one by one, and every field added later must be too. A rework total added as a plain `long` would bring the lost-update bug straight back, and nothing would warn about it. It also does nothing about defect 2: failures would still be swallowed. |
| **Each task returns an immutable result; the main thread combines them** | Yes | **Chosen.** |

Why this one:

- **Nothing is shared, so there is nothing to protect.** A worker only touches local
  variables. `FileTally` and `DailyTally` are records whose constructors keep
  unmodifiable copies (`Map.copyOf`, `Set.copyOf`), so a result cannot be changed after
  it is handed over. Declaring a field `final` is not enough on its own: the original's
  `final` map was still changed by every thread.
- **A field added later is safe by default.** A new total is one more field in the
  record, filled by one thread. It does not need its own locking.
- **It fixes defect 2 at the same time.** A result that travels through a `Future`
  carries the worker's exception with it (see 2.2).
- **It still runs in parallel.** Workers never wait for each other; only the final
  addition is on one thread, and that is 150 small maps. In the same-session timing
  ([timing-before-and-after.txt](docs/evidence/timing-before-and-after.txt)) the fixed
  job takes about 4.0 s for 200 runs on 16 threads against about 10.9 s on 1 thread, and
  the original takes about the same 3.9 s on 16 threads while getting every run wrong.

### 2.2 `submit` and `Future.get`, instead of `execute`

The original used `pool.execute`, which returns nothing, so a crashed worker vanished.
`submit` returns a `Future`; `Future.get` either returns the result or throws an
`ExecutionException` holding the worker's exception. `BatchTally.resultOf` passes a
`TallyException` on unchanged and wraps anything else in a `LogFileException` that names
the log, so no failure can be lost.

### 2.3 Stop on bad input, instead of skipping the bad line

A malformed line, a negative case count, an unknown run type or an unreadable file
stops the job. The alternative was to skip the bad line, count the rest and print a
warning. That was rejected because the result is still a wrong total that looks
normal, which is the failure the plant is trying to escape. A job that stops gets
noticed and fixed before anyone acts on the numbers.

### 2.4 Report the first bad log in file-name order

When several logs are bad, the error names the first one in file-name order, not the
one whose worker happened to fail first. The results are read in the order the logs
were listed, so the same folder always gives the same message, whatever the thread
timing. Collecting every error was considered, but one exact location is enough to
start the fix, and the next run finds the next problem.

### 2.5 No report, one line on standard error, exit code 1

A failed run prints nothing on standard output, so a partial report can never be
mistaken for a real one. The reason goes to standard error, naming the file and line:

```
Tally FAILED, no totals reported: LINE_A_shift01.log line 61: unknown run type "REWORK"
```

Exit code 1 lets the scheduler that starts the night job raise an alert. Printing a
warning inside the report was rejected: a person skimming the totals in the morning
would miss it.

### 2.6 Time limit: fail and stop the workers

If `awaitTermination` returns `false`, the job throws `TallyTimeoutException` (for
example "3 of 150 logs were still being counted") and never adds up the partial
results. `shutdownNow` in a `finally` block asks every worker still running to stop.

**Limitation:** `shutdownNow` only interrupts; it cannot force a thread to stop. A worker
blocked on a slow disk read may carry on until the read returns. That cannot affect the
report, because the job has already failed, and `Main` ends the process with
`System.exit`.

### 2.7 Readers are always closed

`ShiftLogCounter` opens each log in try-with-resources, so the reader is closed on
success and on every exception. Logs are opened with `Files.newInputStream` and read as
UTF-8, rather than through `FileReader`, which uses the platform's default encoding. The
stress harness now shows 30,000 readers opened and 30,000 closed.

### 2.8 How the code is split, and why

The original was one class that parsed, counted, ran threads, printed and ran the
harness. Each part now has one job:

| Class | One job | Why it is separate |
|---|---|---|
| `RecordParser` | Turn one line into a typed record, or throw | Parsing rules live in one place; the counter never sees raw strings |
| `ShiftLogCounter` | Count one log into a `FileTally` | All counting rules are in one `switch` (see section 3) |
| `LogCounter` (interface) | What `BatchTally` needs from a counter | Tests swap in a slow or failing counter to prove the timeout and failure handling |
| `BatchTally` | Run the workers and collect their results | Concurrency is in one class only |
| `DailyTally` | Combine the per-log results | Runs on one thread, after the workers |
| `TallyReport` | Print the report | Output format is in one place and tested on its own |
| `TallyCommandLine` | Commands, error line and exit code | It returns the exit code instead of calling `System.exit`, so it can be tested; `Main` only creates it and exits with its code |
| `LogFiles` | List and open logs, counting readers | Keeps the reader-leak evidence the harness reports |

## 3. Adding rework runs safely

The brief's concern is that a new kind of run quietly breaks the counting. In the
original that is exactly what happens: a `REWORK` line falls through the
`if / else if` and its cases disappear (DIAGNOSIS.md, defect 3). The structure now makes
every place that must change either fail to compile or fail loudly.

**How the guard works:**

1. A run is not a string any more. `ProductionRecord` is a **sealed** interface that
   permits exactly `StandardRun` and `QualityHoldRun`.
2. `ShiftLogCounter` decides how each kind is counted with a `switch` over the record
   that has **no `default` branch**. The compiler checks that this switch handles every
   permitted type.
3. `RecordParser` is the only place a string becomes a type. Its `default` branch throws
   `UnknownRunTypeException`. Until rework is added, a `REWORK` line stops the job with
   its file and line number rather than being dropped.

**The steps to add rework:**

1. Add `record ReworkRun(...) implements ProductionRecord` and add it to the `permits`
   list.
2. **The build now fails.** Checked on 2026-12-02 against commit `8263a82` on a scratch
   copy:
   ```
   ShiftLogCounter.java:[51,17] the switch statement does not cover all possible input values
   ```
   The counting switch cannot be compiled until someone decides how rework is counted.
3. Write the rework rule in that `case`. If rework needs its own total, add a field to
   `FileTally` and `DailyTally`, add it in `DailyTally.combine`, and print it in
   `TallyReport`. Because the results are immutable and combined on one thread, the new
   total needs no locking.
4. Add `case "REWORK" -> new ReworkRun(...)` to `RecordParser`. Until this step, rework
   lines still stop the job loudly; they are never counted as zero.
5. Add tests: parser, counter, combine and report.

**What the compiler does not catch:** step 3's new total has to be carried through
`combine` and printed by hand. If someone adds the field but forgets the report line,
the build still passes. The guard is the tests: `DailyTallyTest` checks each total and
`TallyReportTest` checks every printed line, so a rework test written alongside the
change shows a missing step.
The essential guarantee holds either way: a rework case can never be silently dropped,
because it either fails to compile, fails loudly at run time, or is counted by a rule
someone wrote on purpose.

**Why a `switch` over the sealed type, and not a method on each record** (for example
`run.addTo(tally)`): that would also be checked by the compiler, but it would spread the
counting rules across the record classes and make the records depend on the tally. With
one `switch` the plant's counting rules can be read in one place, and the records stay
plain data.

**Why a sealed type, and not an enum such as `RunType { STANDARD, QUALITY_HOLD }`:** the
compiler only checks an enum `switch` for missing cases when it is written as a switch
*expression*. An ordinary `switch` statement over an enum compiles with a case missing,
and nothing stops someone from writing one. A `switch` over a sealed type with pattern
cases is checked either way. A sealed type of records also lets each kind of run carry
its own data: if a rework run needs to record, say, which rejected run it reprocesses,
`ReworkRun` can have that field without adding an unused field to every other run.

## 4. Behaviour compared with the original

On correct data the report is **exactly the same**: same lines, same order, same
figures (822,257 shippable, 73,815 held, 740 held runs). See
[after/run-once.txt](docs/evidence/after/run-once.txt).

These changes are deliberate:

| Situation | Original | Now | Why |
|---|---|---|---|
| Any log cannot be counted | Printed totals anyway, with stack traces mixed in | No report, one line on standard error, exit code 1 | A wrong total that looks normal is the main risk (2.3, 2.5) |
| Negative case count, e.g. `-50` | Subtracted from the total | Stops the job as a malformed line | A run cannot produce negative cases; it is a data error |
| Field with whitespace at the start or end, e.g. `" LINE_A"` | Totalled as a separate production line, so the real line's total came out short | Stops the job naming the field and its exact value | It looks like `LINE_A` on screen but is a different string; rejecting it fits the parser's rule of not guessing (2.3) |
| Unreadable file | "could not read" on standard output, counted as zero | Stops the job naming the file | Same reason as 2.3 |
| Same run in two logs | Counted twice | Stops the job (section 5) | The one improvement |

## 5. The one improvement: duplicate-run detection

**The problem.** Every fix above makes the *program* reliable. The totals can still be
wrong because of a *person*: if a shift log is copied or sent twice, every run in it is
counted twice. On the fixed code before this change, copying `LINE_A_shift01.log`
raised LINE_A by 5,169 cases and held cases by 596, still showed 740 held runs, and
exited with code 0 ([before/probe-duplicate-log.txt](docs/evidence/before/probe-duplicate-log.txt)).
Nothing warns anyone.

**What it does.** Each log records where every run appears. A run that appears twice in
one log is refused while the log is counted. A run that appears in two logs is refused
when the results are combined. The job then stops in the usual way:

```
Tally FAILED, no totals reported: run LINE_A-S1-1 appears twice: LINE_A_shift01.log line 1 and LINE_A_shift01_copy.log line 1
```

([after/probe-duplicate-log.txt](docs/evidence/after/probe-duplicate-log.txt))

**Value to the business.** An over-count is as harmful as an under-count: dispatch
promises customers stock that does not exist, and the hold list looks bigger than it is.
Copying or re-sending a file is an everyday mistake that needs no bug in the code. With
this check the morning shift never sees those numbers; someone is told which two files
to look at and re-runs the job.

**Value to the next engineer.** The error names the run and both places it was found,
so the fix starts with the right file instead of a hunt through 150 logs.

**How it fits the design.** It adds no shared state. Each worker checks its own log
with its own `RunRegister`; the cross-log check runs inside `DailyTally.combine` on the
main thread, in file-name order, so the same folder always reports the same duplicate.
`DuplicateRunException` is a `TallyException`, so the no-report, exit-code-1 and
"failed loudly" handling all apply without any change to them. 200 stress runs on 16
threads on normal data still came out 200 correct, so the check does not fire by
mistake.

**Assumption.** A run id is unique for the night. The sample data follows the pattern
`LINE_A-S1-1` (line, shift, run number). If the plant ever reuses run ids across days in
one folder, the check would need to include the date.

## 6. Known limitations

- **A stuck worker cannot be forced to stop** (2.6). The job fails correctly; only the
  thread may linger until the process exits.
- **One problem is reported per run** (2.4). A folder with several bad logs is fixed one
  error at a time.
- **Carrying a new total through to the report is checked by tests, not by the
  compiler** (section 3).
