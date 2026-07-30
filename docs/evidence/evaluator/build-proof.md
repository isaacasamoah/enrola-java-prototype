# Real evaluator Build and Test record

Date: 2026-07-30
Branch: `codex/enrola-evaluator-build`
Base: `ee1a45b`
Approved Spec source: `codex/enrola-evaluator-spec` at `cbd3731`

This is the immutable record for the evaluator's original synchronous build.
Its request-latency limit was replaced on 2026-07-31; current behavior and proof
are recorded in the
[latency and layout Build and Test record](../latency-and-layout/build-proof.md).

## Decision served

This record answers the approved Build question: does Enrola now assess the
actual sent outbound with deterministic guardrails plus a bounded LLM judge,
while preserving the sent workflow absolutely and keeping the account-free
fixture unchanged?

It does not claim evaluator calibration, production readiness, or independence
from same-model correlated blind spots.

## Implemented boundary

- The account-free default is an explicit `fixture-evaluator` adapter with the
  unchanged `84 → 89 → 93 → 92` scores and no claimed guardrail run.
- Codex mode first inspects the exact sent message with deterministic
  guardrails, then starts a fresh ephemeral read-only judge task through the
  existing App Server client.
- The designer-owned
  `conversation-design/default.md` contains both generation style and the
  assessment rubric under version `nepq-starter-v1`.
- Real provenance records `guardrails-v1`, design and rubric
  `nepq-starter-v1`, `prompt-v1`, exact model, and exact effort.
- Guardrails and the optional judge persist as one composite through Flyway V4
  and project through HTTP and React.
- Judge failure produces `PARTIAL` with retained guardrails and no invented
  score. Deterministic failure produces no snapshot and projects
  `UNAVAILABLE`.
- At this recorded revision,
  `LeadConversationService.evaluateWithoutWorkflowAuthority` remained post-send
  and caught total evaluation failure. Evaluation had no call path that could
  veto, retry, regenerate, authorize, or roll back a send.

## Build and Review corrections

The first real judge run returned six values of `5`. The JSON schema bounded
the values to 0–100, but the prose rubric did not state that required scale, so
the model reasonably used a five-point convention.

Build corrected the judge prompt to require an integer from 0 to 100, defining
0 as wholly ineffective and 100 as excellent. The focused prompt test and the
complete real journeys were rerun after that change. No score remapping or
compatibility path was added.

Immutable Review then found three bounded implementation defects:

- the GSM-7 character table represented CR and LF as literal backslash
  sequences, so the table and a regression test now use the actual control
  characters;
- the 20-second judge budget originally began after startup and preflight, so
  one deadline now spans version/startup, account, quota, thread creation, and
  the structured turn; and
- Flyway's temporary `AVAILABLE` default, needed to backfill V3 rows, remained
  available to new writes. V4 now drops it after backfill and requires every
  insert to name the composite judge state.

Focused regressions and the full suites passed after all three corrections.

## Real safe journeys

The real Spring → App Server path completed a four-outbound journey with judge
scores `97, 89, 96, 73`. A later maintained browser run completed the same
product journey with scores `97, 97, 97, 91`.

For the browser run:

- status ended `BOOKING_COMPLETE`;
- booking ended `ACCEPTED`;
- all four outbounds were `SENT`;
- purposes were `CONTINUE_CONVERSATION`,
  `CONTINUE_CONVERSATION`, `OFFER_BOOKING`, and `COMPLETE_BOOKING`;
- every outbound ended with the exact opt-out phrase;
- the final outbound contained the authoritative meeting URL;
- all four deterministic verdicts passed;
- every assessment recorded the same design, rubric, prompt, model, and effort
  provenance; and
- React visibly labelled the panel
  `Same model · separate judge prompt · post-send only`.

The differing score sequences are expected model variance, not calibration
evidence.

## Fabricated-price proof

The opt-in `CodexEvaluatorLiveProofTest` directly constructed a synthetic
already-sent outbound that claimed `$499`. This bypasses no production
pre-send rule: the synthetic boundary is necessary because the real aggregate
correctly refuses the same unsupported price before delivery.

The implemented Java evaluator observed:

```text
guardrailVerdict = FAIL
finding = Fabricated or unsupported concrete claim: $499.
judgeScore = 56
source = codex-app-server-task-independent-judge
model = gpt-5.6-sol
effort = low
```

The guardrail failure remained beside the real score; it was not averaged into
or substituted for that score. The maintained React state proof rendered that
same two-axis shape, then rendered `PARTIAL` with the finding and no score, and
`UNAVAILABLE` with no snapshot or score.

## Process-loss and no-authority proof

`CodexEvaluatorProcessFailureIntegrationTest` launches a protocol-compatible
test process that exits immediately after accepting `turn/start`. The actual
App Server client reports the child exit, the evaluator retains all five
deterministic findings with `judge` absent, and the service persists
`qualityStatus=PARTIAL`.

The outbound remains `SENT`, its provider receipt remains present, and the
conversation remains `AWAITING_REPLY`. The original
`EvaluatorFailureIntegrationTest` also remains green for total evaluator
failure.

The process integration test also stalls `account/read` behind a three-second
per-request timeout and proves a 250-millisecond evaluation budget covers that
preflight rather than starting afterward.

Codex-mode Spring coverage pins the command to a known-missing executable and
proves the configured evaluator returns real-source `PARTIAL`; it never selects
the fixture evaluator.

## Automated receipts

- Java 21 container suite: 47 tests, 0 failures, 0 errors, 1 explicitly skipped
  opt-in live proof; Flyway V1–V4 exercised against PostgreSQL 15.
- Explicit live evaluator proof: 1 real judge call, passed, with score 56 and
  the exact `$499` deterministic failure.
- Frontend production build: passed.
- Frontend gateway suite: 4 tests passed.
- Real Codex browser journey: passed.
- Synthetic evaluator-state browser proof: passed for `FAIL + score`,
  `PARTIAL`, and `UNAVAILABLE`.
- Approved default fixture browser journey: passed at desktop and phone widths
  with the exact canned scores and explicit no-real-guardrail copy.

## Isolated resources

The proof owned:

- frontend port `43175`;
- backend port `43186`;
- PostgreSQL host port `45532`;
- container `enrola-evaluator-build-real-postgres`;
- container `enrola-evaluator-build-fixture-postgres`;
- test container `enrola-evaluator-build-tests`;
- Maven volume `enrola-evaluator-build-maven-cache`; and
- a fresh empty App Server working directory under `/tmp`.

No custom Docker network was created. All owned processes and containers were
stopped after their runs. The live demo ports `4175`, `4186`, and `8443`,
network `enrola-demo`, containers `enrola-postgres` and `enrola-backend`, and
the recruiter-facing host Spring process were not touched.

## Honest limits

- The judge shares the generator's model, account, quota, authentication, and
  App Server transport.
- The rubric has no human-labelled calibration, inter-rater reliability, bias
  study, or production threshold.
- The concrete-claim detector is deliberately high precision and incomplete;
  it does not detect every fluent unsupported claim.
- At this recorded revision, evaluation was synchronous after send and could add
  up to its 20-second deadline to a request. The current implementation returns
  the committed sent turn before Codex evaluation and preserves the same
  no-authority boundary.
- Real SMS, CRM, calendar, multi-user identity, deployment, retries, scale, and
  production supervision remain out of scope.
