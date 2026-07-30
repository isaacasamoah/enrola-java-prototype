# Latency and fluid-layout Build and Test record

Date: 2026-07-31
Branch: `codex/enrola-latency-and-layout`
Base: `50b9a938d0ce84e19865ac8bb47c0755d9d21160`

## Decision served

This record answers two live-demo questions from a real recruiter run:

1. does a Codex-generated sent message reach the viewer before the separate
   judge finishes, with an honest visible pending state and durable restart
   convergence; and
2. does the complete React experience remain inside the page at every requested
   width, including the previously unproved middle?

It does not claim faster generation, evaluator calibration, production
supervision, or real provider delivery.

## Implemented transition

Codex mode now commits the authoritative outbound as `SENT` with quality
`PENDING`, then enqueues composite assessment only after transaction commit.
One owned worker reloads the exact sent outbound, runs deterministic guardrails
and the read-only judge, and persists the existing composite snapshot. The HTTP
response is built from the pending aggregate and does not wait for the worker.
The worker takes the same conversation-row lock as workflow mutations only for
its short persistence transaction; the slow assessment remains outside it.
Focused concurrency proof releases an assessment while a lead-reply transaction
holds that lock and observes both writes complete without a 409 or lost state.

React polls only while the newest sent turn is pending. Its quality card says
**Assessing…** and explicitly states that the message is already sent and no
score exists yet. It does not reuse an older score for a newer turn. Polling
stops on `AVAILABLE`, `PARTIAL`, or `UNAVAILABLE`.

The account-free fixture stays synchronous and unchanged. A pre-send refusal
still calls neither sender nor evaluator. Evaluation still has no path to veto,
retry, regenerate, authorize, mutate, or roll back a send.

## Restart and failure semantics

The selected restart meaning is **PENDING is re-evaluated**. Graceful shutdown
marks a context-wide evaluation stop before singleton destruction closes either
App Server client or the datasource. The worker serializes that marker against
its short persistence step. If App Server failure handling returns a partial
observation during shutdown, the worker therefore discards it because shutdown
cancellation is not an assessment verdict. The already committed turn remains
`PENDING`. On startup, Enrola requeues every sent outbound without an evaluation
in each pending conversation, in message order.

A normal judge-only failure still persists deterministic guardrails as
`PARTIAL`. A normal total evaluator failure still persists the existing honest
`UNAVAILABLE` quality state without a fabricated snapshot. This distinguishes
an operational interruption that should resume from a completed assessment
attempt that honestly failed.

The integration proof interrupts two queued sent turns, opens a fresh Spring
context against the same PostgreSQL database, observes both requeued in order,
and reaches two durable score-bearing snapshots. Both provider receipts remain
present, both outbounds remain `SENT`, and the conversation remains in its
legal state.

## App Server prewarm and timings

Codex mode owns independent generation and evaluation App Server clients. It
pre-warms only the generation process, account/quota preflight, and a disposable
thread during backend boot. It creates no Enrola conversation or turn. Focused
Spring proofs cover both a missing command and an exact account-null App Server
response: prewarm logs the failure, Spring remains ready, and import returns
the visible `conversation generation is unavailable` response rather than
crashing boot.

The final managed-login browser journey used the repository's accepted pinned
`codex-cli 0.145.0` boundary, independent generation/evaluation clients, the
shutdown signal, and owned ports. Generation prewarm completed in **765 ms**.

For one real import, the browser observed:

- sent message plus **Assessing…**: **11,442 ms** after click;
- score 96: **22,796 ms** after click; and
- visible assessment lag after the sent message: **11,354 ms**.

The backend log for that same turn split the work into:

- generation: **10,839 ms**; and
- evaluation: **11,660 ms**.

The message therefore became visible after generation while the independent
judge was still running; its evaluation duration was absent from the import
response path.

A controlled application regression holds the preceding evaluator blocked,
then submits Maya's next reply. The second generation starts and the sent
response returns in under two seconds while the first evaluation latch remains
blocked. Separately, an exact Spring dependency-graph assertion proves that the
gateway depends only on the generation client, the evaluator only on the
evaluation client, and the prewarmer only on generation. Together with the
distinct-client assertion, this makes the process-lane boundary enforceable
without claiming the application fake itself exercises App Server stdio.

## Real restart observation

A second real managed-Codex import returned in **12.125621 seconds** with a
`SENT` outbound, quality `PENDING`, and no evaluation snapshot. Its generation
log was **12,100 ms**. The exact owned Spring listener was then terminated while
its evaluation was running.

Before the datasource closed, the worker explicitly logged that shutdown left
the outbound pending; no partial or unavailable result was persisted. On a
fresh backend process against the same owned PostgreSQL database:

- prewarm completed in **715 ms**;
- startup found one pending post-send evaluation;
- the recovered evaluation completed in **11,950 ms**; and
- GET returned quality `AVAILABLE`, one evaluation, score 96, the original
  `SENT` delivery state, and the original legal conversation status.

The database also retained the same non-empty provider receipt. This proves
persistence and convergence across a real process restart, not only an
in-process retry.

## Fluid layout proof

The workspace keeps two columns only while both can fit. At 1152 pixels and
below it becomes one stacked column. Grid children, message text, facts, reply
form, textarea, quick replies, and send control all have explicit shrink or
wrap boundaries.

The focused browser probe asserted exact document width, card containment, and
no escaped element at all required widths:

- [1440](screenshots/layout-1440.png)
- [1280](screenshots/layout-1280.png)
- [1152](screenshots/layout-1152.png)
- [1024](screenshots/layout-1024.png)
- [900](screenshots/layout-900.png)
- [768](screenshots/layout-768.png)
- [390](screenshots/layout-390.png)

The same pending projection was also captured
[before assessment](screenshots/codex-pending.png) and
[after assessment](screenshots/codex-assessed.png). Visual inspection at 1280,
1152, and 390 pixels confirmed that the quality card, send button, and
quick-reply chips remain fully visible.

## Regression evidence

- Backend suite: 63 tests, 0 failures, 0 errors, 2 explicitly skipped opt-in
  live proofs.
- Frontend production build: passed.
- Frontend Vitest suite: 6 tests passed.
- Synthetic React evaluator states: `PENDING`, `AVAILABLE`, `PARTIAL`, and
  `UNAVAILABLE` passed.
- Focused no-overflow probe: passed at all seven requested widths.
- Full deterministic React → Spring → PostgreSQL journey: passed at all seven
  requested widths with the unchanged seven messages, exact opt-out endings,
  meeting link, refusal behavior, and fixture scores `84 → 89 → 93 → 92`.
- Real Codex React → Spring → PostgreSQL → App Server pending-to-score journey:
  passed.
- Real Codex process restart during evaluation: passed.

## Isolated resources and limits

Proof used only owned frontend port `4275`, backend port `4286`, PostgreSQL host
port `45539`, explicitly named `enrola-latency-layout-*` containers, isolated
App Server working directories, and pinned CLI installations under `/tmp`. The
live demo ports `4175`, `4186`, and `8443`, its containers and network, Fedora,
and all live resources were untouched.

The timings are observed examples, not service-level guarantees. Generation
still dominates the response and can vary with model, account, quota, and
transport. The evaluator still shares those dependencies and is not calibrated
as a measurement. Sending remains the local deterministic provider.
