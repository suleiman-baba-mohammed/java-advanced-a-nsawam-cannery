# Diagnosis: Nsawam Cannery nightly tally

Written before any code change. Line numbers refer to the original
`src/main/java/BatchTally.java` (commit `559425b`). Every claim below is backed by a
file in [docs/evidence/before/](docs/evidence/before/), each of which records the exact
command, date, JDK and run time.

## 1. What the stress harness shows

Machine: 8 logical CPUs, JDK 25. Expected answer (`data/EXPECTED.txt`): grand total
822,257, held cases 73,815, 740 held-run notes.

| Run | Wrong | Crashed worker | Correct | Time |
|---|---|---|---|---|
| 200 runs, 16 threads (3 repeats) | 200, 200, 200 | 58, 54, 63 | 0, 0, 0 | ~1.9 s |
| 200 runs, 8 threads | 200 | 60 | 0 | 2.0 s |
| 200 runs, 2 threads (3 repeats) | 199, 200, 200 | 11, 17, 24 | 1, 0, 0 | 2.2 to 3.0 s |
| 200 runs, 1 thread (control) | 0 | 0 | 200 | 2.8 s |

- Log readers: **30,000 opened, 0 closed** in every stress run.
- A single `run` printed 87 lines of `ConcurrentModificationException` stack traces and
  then normal-looking totals: grand 479,140 (expected 822,257), held cases 48,087
  (expected 73,815), 386 held runs (expected 740).
- Probe, 1 thread, one `REWORK` line of 500 cases appended to a copy of the data: the
  harness reports **"5 correct"**. The 500 cases disappear without any message.
- Probe, 1 thread, one line missing its case count: **5 crashed workers**, and the
  harness still reports "5 correct" because the bad line happened to be the last line in
  its file.

### Classification

| Kind | Failures |
|---|---|
| **Intermittent** (changes from run to run) | Wrong totals, wrong held cases, missing held-run notes, worker crashes. Two consecutive 2-thread runs gave grand totals of 674,950 and 721,903. |
| **Only under concurrency, worse under load** | All of the above. With 1 thread the job is right 200 out of 200 times. Crashes rise from 11 to 24 per 200 runs at 2 threads to 54 to 63 at 16 threads. |
| **Deterministic** (every run) | Log readers never closed. Unknown run types dropped. A malformed line always kills its worker. |
| **Possible, not triggered by this data** | Unreadable file counted as zero. Totals printed before the workers finish. |

## 2. Defects, root causes and business risk

Ranked by risk to the cannery, using three criteria in order of weight:

1. **Silent or loud:** a believable wrong report is worse than a visible failure,
   because a visible failure gets re-counted and a silent one gets shipped on.
2. **Effect on the numbers:** defects that change shippable or held totals rank above
   ones that only affect the server.
3. **Likelihood:** happening now ranks above certain later, which ranks above possible.

### 1. Lost updates on the shared tallies (most dangerous)

**What:** all worker threads write to the same three fields: the `totals` map, the
`heldCases` counter and the `warnings` list (lines 19 to 21).

- `totals.put(key, totals.getOrDefault(key, 0L) + value)` (line 49) and
  `heldCases = heldCases + value` (line 51) are read-modify-write sequences. Two threads
  read the same old value, both add, both write, and one addition is lost.
- `addWarning` (lines 60 to 66) is a check-then-act. One thread walks the list looking
  for a duplicate while another thread adds to it. The fail-fast iterator throws
  `ConcurrentModificationException` (line 62), and concurrent `add` calls on an
  `ArrayList` can also lose entries.

**Root cause:** shared mutable state with no coordination. The comment on line 18
("these are final, so they are safe to share") shows the misunderstanding: `final`
stops the field from pointing at a different map. It does nothing to stop the map
itself from being changed by sixteen threads at once.

**When it happens, and why it is intermittent:** a lost update only happens when two
threads touch the same value in the same few nanoseconds. Which threads overlap, and
when, is decided by the operating system's scheduler and differs every run. There are
only three line keys, so every worker is constantly hitting the same entries. That is
why failure is nearly certain at 2 or more threads, and why the size of the error is
never the same twice. With 1 thread nothing overlaps, so the result is always right.

The crash only happens when one thread is in the middle of scanning the warnings list at
the exact moment another thread adds to it. The iterator notices the list changed
underneath it and throws. With 2 threads that overlap is rare. With 16, there is almost
always someone scanning while someone else adds, which is why crashes rise from 11 to 24
per 200 runs at 2 threads to 54 to 63 at 16 threads.

**Business risk:** this is the defect that produces the numbers the plant acts on. It
under-reports shippable stock on almost every run. In the sampled failing runs the grand
total was short by between 12,931 and 569,477 cases. The job exits normally and the
report looks plausible, so nobody can tell a bad morning from a good one. That is
exactly why the team has gone back to counting by hand.

Worse, the lost entries in the warnings list are the morning shift's notice of which
runs are on quality hold (line 21: "one note per held run, for the morning shift"). One
run reported 386 held runs instead of 740. A run missing from that list is held stock
nobody has been told about, and it could be shipped before it clears quality. For a food
producer that is a safety and recall risk, not only a counting error.

It is the most dangerous defect because it is **frequent, silent, lands directly in the
figures used to plan shipments, and can hide held stock from the people who must keep
it off the trucks.**

### 2. Worker failures are swallowed

**What:** files are handed to the pool with `pool.execute(...)` (line 71). `execute`
returns nothing, so when a worker throws, its remaining lines are never counted and the
main thread is never told. `tally` goes on to sum whatever is in the map.

**Root cause:** fire-and-forget task submission. No `Future` is kept, so no failure can
be observed.

**When it happens:** the swallowing itself happens every time, but it only does damage
when a worker crashes. It therefore takes on the timing of whatever causes the crash:
intermittent and load-dependent for the race in defect 1, deterministic for the bad
input in defect 4.

**Business risk:** this turns every crash, from any cause, into a silently short total.
It is the reason defects 1 and 4 are invisible instead of loud. The stack traces go
to the console of a night job nobody watches, and the numbers still get printed.

### 3. Unknown run types are silently ignored

**What:** the record type is checked with `if (type.equals("STANDARD")) ... else if
(type.equals("QUALITY_HOLD"))` (lines 48 to 53). Any other type falls through and is
dropped. The REWORK probe confirms it: 500 cases vanished and the harness called the
run correct.

**Root cause:** the record kind is a raw string compared in one long method (lines 38 to
58) that reads, parses, classifies and counts all at once. Nothing forces every place
that handles a record kind to be updated when a new kind is added.

**When it happens:** deterministic. Every unknown record is dropped on every run,
regardless of thread count; the probe shows it with a single thread.

**Business risk:** on the first night rework records appear, every rework case will be
missing from the report. That is the exact "a new kind of run
quietly broke the counting" failure the plant manager described.

### 4. Bad input becomes a silent shortfall

**What:**
- An `IOException` on opening or reading a file is caught and only printed (lines 55 to
  57), so the whole file counts as zero.
- A line with too few fields (`ArrayIndexOutOfBoundsException` on `p[3]`) or a
  non-numeric count (`NumberFormatException`, line 47) kills the worker, which then goes
  through defect 2.

**Root cause:** no validation of input lines, and errors are logged instead of being
handled.

**When it happens:** deterministic. The same bad file or line fails the same way on
every run, with any number of threads. It does not occur in the sample data; the probe
shows it with a single thread.

**Business risk:** a truncated log from a line's terminal, or a file locked at the wrong
moment, removes a whole shift of production from the report without failing the job.
The error message, if anyone sees it, does not say which line in which file.

### 5. Log readers are never closed

**What:** `openLog` returns a reader that is never closed (line 40), not even on
success: 30,000 opened, 0 closed. The `FileReader`/`BufferedReader` API is also the
legacy route; `Files.newBufferedReader` is the modern one.

**Root cause:** no try-with-resources around the reader.

**When it happens:** deterministic. Every file read leaks one reader, on every run and
at every thread count, including 1.

**Business risk:** each file handle is released only when the garbage collector gets
round to it, so a long-running process runs out of handles. That is the "too many open
files" halt. It is visible, so on its own it is the defect people notice most. It
becomes dangerous through defect 4: once handles run out, opening the next log throws
an `IOException`, which is caught and printed, and that file silently counts as zero.

### 6. Totals can be printed before the work is finished

**What:** `pool.awaitTermination(1, TimeUnit.MINUTES)` returns `false` if workers are
still running when the minute is up. The result is ignored (line 73), the partial map
is summed as if complete, and the unfinished workers are never told to stop
(`shutdownNow` is never called).

**Root cause:** the return value of a blocking wait is treated as if the wait always
succeeds.

**When it happens:** only when a run takes longer than the one-minute limit. That
depends on data volume, disk speed and machine load, so it would come and go from night
to night. It is not triggered by today's data, which finishes in about 10 ms per run.

**Business risk:** the risk grows with the business. More lines, more shifts or a slow
disk will eventually push a night past the limit, and that night's report will be
partial with no warning.

## 3. Ranking summary

| Rank | Defect | Seen in data | Silent wrong number? |
|---|---|---|---|
| 1 | Lost updates on shared tallies | Nearly every run with 2+ threads | Yes |
| 2 | Worker failures swallowed | 11 to 63 runs per 200 | Yes |
| 3 | Unknown run types ignored | Every run once rework starts | Yes |
| 4 | Bad input becomes zero | Probe only | Yes |
| 5 | Readers never closed | Every run | No on its own; yes through defect 4 |
| 6 | Partial totals after a timeout | Not with current volume | Yes |
