# AI-Use Log

Tool used: Claude Code (Opus 5.5), working in my local copy of this repository.

## How I used AI
- AI suggestions are hypotheses. I act on one only once I have evidence I can show:
  stress-harness output, a probe, or a test.
- Before any code was written I had each proposed fix explained until I understood the
  problem and the fix, and I approved or rejected every design decision myself.
- Claude Code ran builds, tests, the stress harness and git commands in my local
  repository, and pushed feature branches. It never merged anything: I opened and merged
  every pull request on GitHub myself.
- Work went in small steps (one change, its tests, a commit, a pull request) so I
  could review each change on its own.
- Decisions are mine: what to fix, how, what to leave alone, and what ships.

## Log
| # | Date | What I asked, and why | What I checked, kept, changed or rejected |
|---|------|-----------------------|--------------------------------------------|
| 1 | 2026-12-02 | Before asking for anything, I had already identified the problems in the starter code and suggested a fix for each, in my handover document. I then asked what Claude Code saw in the code, compared with what I had pointed out and suggested | Used the comparison to check and sharpen my own list, not to replace it. Where an explanation was too dense for me I had it redone one idea at a time (a kitchen analogy: cooks for threads, a slip each for per-log results, a buzzer for the `Future`). I approved the order of work only once I understood each problem and fix. |
| 2 | 2026-12-02 | My handover also listed the design choices I still had to make: atomics and concurrent collections, or each log returning its own immutable result; and recording bad input and carrying on, or failing loudly. I asked for the trade-offs of each | Chose both myself: every log returns its own result (my "apply immutability" idea made concrete), and the job stops on bad input instead of skipping it. Reasons are in DESIGN.md, sections 2.1 and 2.3. |
| 3 | 2026-12-02 | Asked how the job should behave when the tally fails or runs past its time limit | Chose to report the first bad log in file-name order, print no report, write one error line and exit with code 1, and on a timeout fail and stop the workers rather than wait longer. Reasons are in DESIGN.md, sections 2.4 to 2.6. |
| 4 | 2026-12-02 | Asked to build and test with Maven | Maven was not installed; I pointed to the Maven bundled with IntelliJ instead of installing anything new. |
| 5 | 2026-12-02 | Step 2 tests failed on Windows because the temporary folder could not be deleted while readers were still open | Chose the temporary workaround (leave the test folder in place, with a comment saying why) so the reader-leak fix could land as its own step. The workaround was removed once readers were closed. |
| 6 | 2026-12-02 | The fix for the shared tallies was first proposed as one commit (per-log results, futures, merge, report class, harness counter) | Rejected it as too much in one commit. Had it split into six commits so each can be reviewed and explained on its own. |
| 7 | 2026-12-02 | A suggested change altered the message printed by `generate` | Had it restored to the original wording, because the brief requires the same output as the original. |
| 8 | 2026-12-02 | A report test using two logs on 8 threads failed now and then | Recognised it as the original race showing up in the test, not a fault in the fix. It was replaced by a report test built from a fixed `DailyTally`, which cannot race. |
| 9 | 2026-12-02 | The after-fix timings looked slower than the before-fix timings | Did not accept a fix that looked slower without checking. The original code re-run in the same session was slower too, so the machine was busier. Kept the same-session comparison in `docs/evidence/timing-before-and-after.txt` instead of comparing runs taken at different times. |
| 10 | 2026-12-02 | Asked for refinement of the suggested ideas for the one improvement | Chose duplicate-run detection. Before approving it I asked what it would do, how it differed from what the code already did, and why it helps the business. Had the comparison table corrected where it said the held-run count "looks fine": the count stays the same, which hides the duplicate. |
| 11 | 2026-12-02 | Asked for evidence for the improvement | Approved it only with a before and after probe on the same copied log: before, LINE_A is over by 5,169 cases and the job exits 0; after, it stops naming the run and exits 1. Also asked for 200 stress runs on normal data, to show the check does not fire by mistake (200 correct). |
| 12 | 2026-12-02 | Asked for drafts of DESIGN.md and this log | Reviewed both before committing. The claim that a new run type breaks the build was re-checked on the current code: adding `ReworkRun` fails to compile at `ShiftLogCounter.java:51`. |
| 13 | 2026-12-02 | Commit messages and pull request titles and descriptions | Kept them free of AI attribution; this log is the only place AI use is recorded. Read each pull request before merging it. |
