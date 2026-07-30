# Proof record and honest limits

This page is the engineering trust record behind Enrola's public README. It
separates what the repository demonstrates from what it deliberately does not
claim, and links each material claim to the design, review, and observed
evidence that supports it.

## What this repository proves

This repository proves that the intended authority boundaries can be expressed
cleanly in a small Java application and experienced through the real React →
Spring → PostgreSQL path. Its tests cover the legal transition matrix, `STOP`
at every supported stage, pre-send refusal and generated-text
self-whitelisting, automatic sends, refused completion confirmation, ordered
persistence, V1 through V5 migration from an empty database,
evaluator-failure isolation, composite evaluation recovery, process-exit
degradation, and completed and refused-conversation restart recovery.

The default mode proves a fixed seven-message conversation with four automatic
outbounds. The entire deterministic journey is checked byte for byte, including
message text, purposes, meeting link, opt-out ending, fixture scores
`84 → 89 → 93 → 92`, and a null conversation-design version. It needs no model
account, credentials, or network model call.

The opt-in Codex mode proves patient, acceptance, stall, fit-gap, scope-limit,
and aggregate end-stop journeys through managed ChatGPT sign-in, versioned
conversation design and rubric, and bounded degraded states. Codex proposals
use the same durable refusal machinery as local proposals, while evaluation
attaches only after a successful send. Codex assessment now leaves the request
path: React first receives the durable sent turn as `PENDING`, then polls until
the composite result is persisted.

## Purpose freedom v2

Purpose freedom v2 replaced the earlier turn-count schedule with a legal set
computed from the conversation's current state. For a consent-active
`READY_TO_SEND` conversation below the end-stop, Codex can choose only from
that set, and Java checks the choice again before preparing and sending a
message:

- `CONTINUE_CONVERSATION` is legal.
- `OFFER_BOOKING` becomes legal after at least one lead reply while no booking
  has been offered.
- `COMPLETE_BOOKING` becomes legal after an offer.
- At 11 sent outbounds, normal purposes disappear and only
  `CLOSE_CONVERSATION` remains.
- The graceful close is the twelfth and final automatic outbound. It records
  terminal `CLOSED`, after which the legal set is empty.
- An opted-out, awaiting-reply, booked, closed, or already capped conversation
  has no legal outbound purpose.

The current real-model evidence uses Tess, records
`designVersion: "nepq-starter-v2"` on every quoted outbound, and covers six
journeys: patient questioning, explicit acceptance, a stall followed by later
acceptance, unsupported fit, an out-of-record question, and the twelfth-message
end-stop. The transcripts, judge observations, legal-set checks, deterministic
contract, regression results, and exact end-stop boundary are preserved in the
[purpose-freedom v2 proof](evidence/conversation-design/purpose-freedom-v2-proof.md).
The [Anna reference](evidence/conversation-design/anna-reference.md) and
[earlier v1 proof](evidence/conversation-design/proof-run.md) remain available
as historical design evidence.

The v2 proof deliberately uses a synthetic “AI for Beginners” record containing
only a course name and authoritative meeting URL. That forces the model to
admit uncertainty about course coverage, coding fit, and other courses. It
does not calibrate the same-model judge, prove model independence, exercise a
real SMS provider, or widen the accepted single-operator App Server boundary.

The end-stop setup uses domain-owned sent/reply pairs rather than consuming
quota to make a model wander for 11 turns. The twelfth turn itself crosses the
real App Server boundary. The aggregate and controller projection remain the
authority for the end-stop claim, and there is no focused
persisted-and-restarted `CLOSED` journey claimed by this proof.

## Safety and workflow authority

Java owns consent, opt-out, send eligibility, booking progress, message-text
eligibility, persisted messages, and evaluation linkage. The model receives
quoted application data as untrusted input and may propose a purpose and text;
it cannot authorize either.

Before an automatic send, the aggregate rejects unsupported constrained facts,
missing exact opt-out wording, and unresolved placeholders. In Codex mode, the
gateway's structured output caps a draft at 480 characters and the App Server
task instructs the model to ask no more than one question; those two constraints
are not provider-independent aggregate hard rules. The deliberately unsafe
`POST /api/v1/local-demo/scenarios/maya/refused-price/import` route makes that
boundary inspectable: its `$499` proposal is retained as `REFUSED`, with no
sender receipt and no evaluation.

These deterministic checks are intentionally narrow. Recognized values can
catch crude inventions while still missing fluent qualitative invention,
misleading paraphrase, omitted caveats, or unsupported claims without a
recognized token. Exact opt-out wording does not prove that the policy is
legally sufficient in any jurisdiction, that consent was valid, or that a
recipient understood it. The full rule boundary is in the
[backend design record](spec/backend.md#rules-and-limits).

Eligible messages cross the sender port automatically; there is no
approve-and-send state. Post-send evaluation may observe a sent message, but it
has no path to veto, retry, regenerate, authorize, mutate, roll back, or
otherwise affect delivery.

## Default and Codex modes

The account-free default uses a deterministic local generator and keeps the
exact canned `84 → 89 → 93 → 92` scores labelled **Fixture quality example**.
Those fixture scores do not inspect message text and do not run real
guardrails. The deterministic generator does not read the versioned
conversation-design document and projects `designVersion: null`.
Its accepted course-chat fixture uses the authoritative
`https://meet.example.invalid/diploma-community-services-chat` meeting link,
not an enrolment link.

Codex mode uses the official `codex app-server --stdio` protocol for both
generation and post-send evaluation. The current accepted proof boundary is
`codex-cli 0.145.0`, one user, their own machine, managed ChatGPT account, and
quota. It does not silently select the local fixture if generation or
evaluation is unavailable.

In the React viewer, Codex mode lets the operator play Maya with a
480-character composer and three editable quick replies. Maya's exact reply is
persisted before Enrola begins composing.

The versioned conversation-design document owns pacing, voice, the choice among
Java's currently legal purposes, generation style, and the assessment rubric.
Java still owns the safety contract. The document may contain a shared
`## Voice` section and must contain `## CONTINUE_CONVERSATION`,
`## OFFER_BOOKING`, `## COMPLETE_BOOKING`, `## CLOSE_CONVERSATION`, and
`## Assessment rubric`. The bundled design is
[`nepq-starter-v2`](../backend/src/main/resources/conversation-design/default.md).
A local designer may point `ENROLA_CONVERSATION_DESIGN` at an absolute Markdown
file for iteration. Codex-mode boot fails with a named error when the document
is missing a required section, repeats or invents a section, or leaves one
empty. A first line of `version: <slug>` supplies the version; otherwise Enrola
records a SHA-256 content version. Every Codex proposal persists and projects
that resolved version, including a proposal that Java refuses before send.

If generation becomes unavailable after Maya replies, her exact text remains
visible and durable. Refreshing restores one bounded recovery attempt for
Enrola's response. A dead App Server stays unavailable: the adapter does not
respawn it and never falls back to deterministic copy.

At boot, Codex mode pre-warms the owned App Server and one disposable thread.
Prewarm failure is logged but does not crash Spring; a subsequent import
exposes the existing visible generation-unavailable response. Per-turn logs
record generation and evaluation durations separately.

## Managed ChatGPT security boundary

The official App Server owns and refreshes its credential. Enrola has no API
key, bearer-token, external-token, or credential-storage path and displays only
the documented approval URL, one-time code, and bounded availability state.

That conduct boundary is not a structural-isolation claim. The documented
`codex-cli 0.145.0` controls did **not** prove structural read isolation for the
agent turn. The demo accepts that caveat; it does not relabel the integration
as safe. The caveat must be lifted before any multi-user, deployed, or
production claim. The original engineering rejection, Isaac's explicit
demo-scope override, the rules that still apply, and the path to lifting the
caveat are preserved in the
[managed ChatGPT generation decision record](spec/codex-signin.md).

## Post-send assessment

Codex mode presents two separate axes after a message has been sent:

- deterministic guardrails inspect the exact sent artifact for unsupported
  concrete values, exact opt-out wording, SMS shape, template residue, and
  competing next steps; and
- a fresh judge task scores context use, relevance, empathy and tone,
  grounding, clarity, and next step from 0 to 100. The displayed score is the
  rounded mean of those six values.

A deterministic `FAIL` is never averaged into the judge score, so a coherent
result such as `FAIL + 56` remains visible. The judge uses the same model,
managed account, quota, and App Server protocol as generation, but its own
client process and transport plus a fresh thread and separate prompt. The exact
claim is:
**Same model · separate judge prompt · post-send only.**

This establishes task and structural separation from generation. It does not
establish independence from correlated blind spots in the shared model, judge
validity, score calibration, or production operating behavior. Codex-mode
scores are real model observations, not validated measurements.

Every real snapshot records guardrail, design, rubric, prompt, model, and effort
versions. Judge unavailability preserves deterministic findings as `PARTIAL`
and creates no score. A deterministic evaluation failure creates no snapshot
and projects `UNAVAILABLE`. Neither path fabricates a successful assessment or
changes delivery. The design is in the
[evaluator specification](spec/evaluator.md); the observed implementation and
failure evidence is in the
[evaluator Build and Test record](evidence/evaluator/build-proof.md).

While the latest sent outbound is `PENDING`, React shows **Assessing…**, states
that the message is already sent, and renders no score. It never projects an
older snapshot as the latest turn's result. Shutdown interruption leaves the
durable pending state; startup requeues every missing assessment in message
order. The real pending-to-score timing, process-restart observation, and
no-overflow sweep are in the
[latency and layout record](evidence/latency-and-layout/build-proof.md).

## Verification recipes

### Account-free checks

The frontend production build and focused gateway tests run with:

```sh
cd frontend
npm ci
npm run check
```

The backend suite covers the domain, HTTP boundary, Flyway migrations,
persistence and restart, evaluator degradation, and App Server process loss:

```sh
docker run --rm \
  -e TESTCONTAINERS_HOST_OVERRIDE=host.docker.internal \
  -v /var/run/docker.sock:/var/run/docker.sock \
  -v enrola-maven-cache:/root/.m2 \
  -v "$PWD/backend":/workspace \
  -w /workspace \
  maven:3.9.11-eclipse-temurin-21 \
  mvn --batch-mode test
```

With the three quickstart processes running, the maintained browser journey
exercises the full deterministic interaction and asserts no page overflow at
1440, 1280, 1152, 1024, 900, 768, and 390 pixels:

```sh
cd frontend
npx playwright install chromium
npm run test:browser
```

The focused Codex composer and pending-card containment probe uses synthetic
HTTP projections only:

```sh
cd frontend
npm run test:browser:layout
```

For an explicitly authorized managed-login run against owned local resources,
the real pending-to-score browser probe is:

```sh
cd frontend
ENROLA_RUN_CODEX_LATENCY_PROOF=true \
  npm run test:browser:codex-latency
```

It consumes managed ChatGPT quota. It proves the React → Spring → PostgreSQL →
App Server order and timings, not a latency guarantee.

### Opt-in purpose-freedom proof

The old Codex browser script assumed the deterministic four-outbound schedule.
Purpose freedom replaces it with an opt-in, meaning-driven App Server harness
that emits every transcript and post-send judge result:

```sh
cd backend
ENROLA_RUN_LIVE_PURPOSE_PROOF=true \
  mvn --batch-mode -Dtest=CodexPurposeFreedomLiveProofTest test
```

It consumes managed ChatGPT quota and is excluded from the ordinary suite. It
proves purpose freedom through Java → App Server. The separate latency browser
probe proves one real Codex React rendering journey; it does not repeat the
multi-journey purpose-freedom corpus.

### Process-loss browser probe

The process-death probe is destructive only to the verified backend-owned
child. Identify the one direct child by PID, parent PID, and exact
`codex app-server --stdio` command, stop only that PID, then run:

```sh
cd "$(git rev-parse --show-toplevel)/frontend"
npm run test:browser:codex-unavailable
```

The Java backend must remain alive. The probe expects a visible unavailable
state, no rendered Enrola message, and no conversation locator. Restart Spring
afterward; the adapter intentionally does not respawn or fall back.

### Evaluator display-state probe

The evaluator display states can be exercised without an account:

```sh
cd "$(git rev-parse --show-toplevel)/frontend"
npm run test:browser:evaluator-states
```

This routes synthetic backend projections only into the real React interface;
it does not claim those projections traversed Java. The Java suite separately
proves the domain, persistence, no-authority, and process-loss boundaries.

The opt-in `CodexEvaluatorLiveProofTest` is excluded unless
`ENROLA_RUN_LIVE_EVALUATOR_PROOF=true`. It consumes managed ChatGPT quota and
exists only for an explicit real-evaluator proof run.

## Design, proof, and review map

| Surface | What was specified | What was proved | What was independently reviewed |
|---|---|---|---|
| React experience | [Frontend design record](spec/frontend.md) | [Browser proof](evidence/frontend/browser-proof.md) and [Build verification](evidence/frontend/build-verification.md) | [Spec Review](evidence/frontend/spec-review.md) and [Implementation Review](evidence/frontend/implementation-review.md) |
| Java authority and persistence | [Backend design record](spec/backend.md) and [HTTP contract](spec/backend-contract/conversation-api.yaml) | [Proof run](evidence/backend/proof-run.md), [HTML verification](evidence/backend/html-verification.md), and [Build verification](evidence/backend/build-verification.md) | [Spec Review](evidence/backend/spec-review.md) and [Implementation Review](evidence/backend/implementation-review.md) |
| Managed ChatGPT generation | [Security and sign-in decision record](spec/codex-signin.md) | [Research](evidence/codex-signin/research.md) and [real proof run](evidence/codex-signin/proof-run.md) | The rejected architecture, accepted bounded override, and residual decision are retained together in the [decision record](spec/codex-signin.md) |
| Conversation design and purpose freedom | [Versioned conversation design](../backend/src/main/resources/conversation-design/default.md) | [v1 proof](evidence/conversation-design/proof-run.md), [Anna reference](evidence/conversation-design/anna-reference.md), and [v2 proof](evidence/conversation-design/purpose-freedom-v2-proof.md) | Review corrections and the final legal-set, end-stop, and proof boundaries are reflected in the [current v2 record](evidence/conversation-design/purpose-freedom-v2-proof.md) |
| Real post-send evaluator | [Evaluator design record](spec/evaluator.md) | [Proof run](evidence/evaluator/proof-run.md) and [Build and Test record](evidence/evaluator/build-proof.md) | [Focused Spec Review](evidence/evaluator/spec-review.md); implementation review corrections are recorded in the [Build and Test record](evidence/evaluator/build-proof.md#build-and-review-corrections) |
| Deferred assessment and fluid layout | Current contract in [Architecture](architecture.md) and the [HTTP contract](spec/backend-contract/conversation-api.yaml) | [Latency and layout Build and Test record](evidence/latency-and-layout/build-proof.md) | Review outcome is recorded in the latency and layout record |

## What this does not prove

This repository does **not** prove:

- structural isolation of the Codex agent turn at `0.145.0`;
- real-model calibration or production operating behavior;
- evaluator validity, calibration, or independence from same-model correlated
  blind spots;
- real SMS, CRM, or calendar delivery;
- user identity, multi-tenancy, or production security;
- deployment, scale, provider retry behavior, or production readiness.

The default quality scores are explicitly labelled fixtures. Codex-mode scores
are real model observations, but their validity and calibration are not
claimed. Both paths prove the lack of workflow authority. The official App
Server owns managed ChatGPT credentials outside Enrola; the bounded demo
accepts the unproved structural-isolation caveat without weakening the
no-token-handling conduct rules.

The account-free browser journey proves the real React → Spring → PostgreSQL
experience for the fixed demo. The opt-in v2 proof crosses Java → App Server
for its purpose-freedom corpus. One separate opt-in latency run proves a real
Codex React → Spring → PostgreSQL → App Server pending-to-score journey and
restart proof, but not the entire purpose corpus through React. Synthetic
evaluator and layout projections cover focused rendering states while the Java
suite separately proves persistence and no-authority behavior. These pieces
remain complementary evidence, not a production end-to-end claim.
