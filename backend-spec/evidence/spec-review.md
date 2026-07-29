# Focused Spec Review — Enrola Java/Spring Boot backend

Date: 2026-07-29
Verdict: `ready for human Spec Gate`

## Immutable review target

- Repository:
  `/Users/isaac/Documents/Codex/2026-07-28/enrola-java-prototype`
- Branch: `codex/enrola-java-backend-spec`
- Spec revision: `bcf4de3b99ede595fafafd47d59f7dd143125cb6`
- Proof revision: `d153c1c0e949eb315de4b8b942acb06c92a7b9ce`
- Worktree at review dispatch: clean

The proof revision is an ancestor of the Spec revision. The backend proof
source was unchanged between them.

## Scope reviewed

The independent reviewer read:

- the complete governing backend brief;
- the approved frontend `SPEC.md`, root `spec.html`, implementation, tests,
  deterministic Maya scenario, and evidence;
- `backend-spec/SPEC.md`;
- the proposed OpenAPI contract and observed example view;
- the proof source, full-context tests, and proof record;
- the primary Spring Boot, Java 21, and Codex App Server references cited by
  the Spec.

The reviewer independently ran the four deterministic Spring scenarios from a
temporary Git archive outside the working tree. All four passed.

## Material findings

None.

## Intent fidelity

The reviewed design preserves the brief:

- Java owns durable lead, consent, opt-out, conversation, message, booking, and
  evaluation facts plus all legal transitions.
- Eligible outbound messages send automatically; no approve-and-send state,
  command, or interface exists.
- STOP is recognized before any model boundary and becomes terminal.
- Booking completion means an accepted course-chat handoff, not a claimed
  calendar booking.
- The model may propose structured interpretation and draft content but cannot
  mutate domain state, authorize sending, or persist directly.
- Evaluation is a separately invoked and versioned port with its own
  configuration, persistence, and calibration obligation. It cannot block or
  reverse delivery and is not presented as the generator grading itself.

## Architecture judgment

The reviewer found the modular monolith, pure aggregate, explicit ports, thin
Spring MVC adapter, `JdbcClient` persistence target, and deterministic seams
appropriately small for the interview-sized flow. The clean-transition
contract removes the frontend's parallel state authority when the backend is
built instead of retaining compatibility wrappers or two canonical paths.

Alternatives such as TypeScript, JPA, WebFlux, microservices, or an external
workflow engine remain credible but do not better settle this bounded decision.

## Evidence judgment

The deterministic proof materially establishes:

- Spring can host the intended domain and HTTP boundaries cleanly;
- import can cause the first eligible outbound to send automatically;
- the approved three-reply scenario reaches the bounded booking terminal;
- STOP suppresses later outbound;
- evaluator snapshots remain independently sourced and versioned;
- completed and opted-out conversations reject later replies.

The author additionally observed the direct HTTP response bodies for import,
all three replies, completion, and STOP. The browser available to the author
blocked loopback JSON display, so that limitation is explicit and no browser
claim is made for the API proof.

## Honest limitations

The following remain proposed and belong to Build or later separately
authorized work:

- PostgreSQL storage, migrations, restart persistence, and transaction tests;
- evaluator outage behavior in the real client;
- React-to-Spring integration and the experienced browser journey;
- model-backed generation or evaluation and human calibration evidence;
- SMS, CRM, authentication, multi-tenancy, deployment, or any external
  production service.

The reviewer reproduced the automated scenarios but did not repeat the live
HTTP observation. That does not weaken the gate because the author recorded
the direct-response observation and the review independently confirmed the
same application boundary through full-context tests.

## Human decision

Approve the exact Java 21 / Spring Boot 4.1 foundation for Build, including:

- Java-owned durable facts and legal transitions;
- one-step import-triggered automatic first send;
- automatic eligible follow-up sends without human approval;
- separate generator and evaluator boundaries;
- PostgreSQL plus explicit `JdbcClient` as the proposed durable persistence
  target;
- the clean replacement of frontend state authority described by the Spec.

Or return the Spec for rework, naming the intent or tradeoff that should change.
The one experience choice to accept knowingly is that import-triggered first
send replaces the approved client's current two-click import-then-start pacing.
