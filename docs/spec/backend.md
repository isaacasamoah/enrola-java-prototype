# Backend design record

Date: 2026-07-29
Status: implemented

## Design thesis

Java owns the conversation's facts and legal transitions. A model boundary may
propose structured interpretation and draft content, but it cannot mutate
state, authorize a send, or persist. The aggregate deterministically checks the
draft itself before delivery. Evaluation is invoked separately, stored with
provenance, and cannot block, reverse, or rewrite delivery.

The implementation should be proportionate to an interview demo: one modular
Spring Boot application, a pure aggregate, explicit ports, explicit SQL, and
enough real persistence to make refresh and restart behavior honest.

## Intended journey

1. Import the fictional Maya lead.
2. Java creates the conversation and immediately sends the first eligible
   outbound through the sender port.
3. The local provider boundary supplies each deterministic reply.
4. Java checks consent, STOP, terminal state, and send eligibility before
   producing another outbound.
5. A separate evaluator appends a quality snapshot after a sent turn.
6. Acceptance of a course chat produces a confirmation with one meeting link.
7. Only the provider-receipted confirmation send completes the bounded booking
   intent.

“Booking complete” means the lead accepted a course-chat handoff. It does not
claim that a calendar event was created.

> **Completion and its confirmation are the same act. A booking cannot be
> recorded as accepted unless the confirming message was sent.**

## Architecture decision

Use a Java 21 / Spring Boot modular monolith:

```text
Spring MVC
    |
LeadConversationService
    |
    +-- Conversation aggregate
    +-- ConversationRepository
    +-- ConversationModelGateway
    +-- ConversationEvaluator
    +-- OutboundMessagePort
    `-- IdentifierSource + Clock
```

The aggregate is ordinary Java and has no framework annotations. Spring owns
composition, HTTP, transactions, and profile selection. PostgreSQL is mapped
through explicit `JdbcClient` statements and versioned writes. Flyway owns the
schema from an empty database.

This keeps the central rules easy to read while leaving database, generation,
evaluation, and delivery as replaceable adapters.

## Authority invariants

- Only the aggregate changes consent, conversation status, booking intent, and
  message state.
- STOP is normalized and applied before any model proposal is requested.
- An eligible outbound sends automatically; there is no approve-and-send state.
- A model proposal is data, not a command.
- Evaluation is linked to an already sent outbound.
- Evaluation failure cannot roll back or alter delivery.
- `BOOKING_COMPLETE` requires a sent `COMPLETE_BOOKING` outbound with a provider
  receipt; completion is not available as a separate method or transition.
- Completed and opted-out conversations reject later replies.
- Ordered messages and immutable evaluation snapshots survive application
  restart.
- Optimistic versions prevent silent lost updates.

## Persistence

The repository stores:

- lead facts and consent;
- conversation status, version, and booking intent;
- ordered inbound and outbound messages;
- delivery status, send mode, outbound purpose, and nullable conversation-design
  version provenance;
- immutable evaluation snapshots with source and evaluator version.

It deliberately does not persist framework objects, provider-specific protocol
objects, or prompt internals.

## HTTP boundary

The generic application routes import a lead and query a conversation. Fixture
progression and re-evaluation routes exist only under the `local-demo` profile.
The reviewed contract and example projection are preserved in
[`docs/spec/backend-contract/`](backend-contract/).

React treats the returned projection as authoritative. It cannot request an
illegal state transition or reconstruct domain state locally.

## Adapters

The default `ConversationModelGateway`, evaluator, sender, clock, identifiers,
lead, and reply sequence are local fixtures. They make the full authority and
persistence path repeatable without an account. An explicit
`ENROLA_GENERATION_PROVIDER=codex` mode may replace only the model gateway with
the official local App Server adapter. It does not replace the aggregate,
sender, evaluator, persistence, or HTTP boundary.

Evaluator turns one through four have hand-written local assessments. Every
later legal outbound receives a truthful generic six-signal result rather than
throwing because a fixture index is missing. Genuine evaluator failure remains
separate and still produces `UNAVAILABLE`.

These fixtures prove the shape of the boundary. The opt-in Codex adapter proves
one real proposal path, not model calibration, structural read isolation at
`0.145.0`, or production operating behavior.

## Pre-send hard-rule amendment

Date: 2026-07-30
Decision: hard rules run before send; conversation quality remains post-send.

This is the existing aggregate becoming stricter, not a new evaluator or policy
subsystem. `Conversation.prepareAutomaticOutbound` now returns either a prepared
outbound or a durable refused outbound. `LeadConversationService` calls the
sender and evaluator only for the prepared case. `ConversationModelGateway` is
unchanged, and no hard rule makes a model call.

### Failure behavior

Choose **reject and surface**:

- append the proposed text to the ordinary conversation history as a
  `REFUSED` outbound;
- attach the exact typed rule failures to that history entry;
- keep the conversation `READY_TO_SEND`;
- do not call the sender or evaluator; and
- do not retry automatically.

This makes the authority boundary visible to a stranger and preserves a
recoverable conversation. Reject-and-re-propose was rejected because even a
bounded automatic loop hides the first refusal and makes the deterministic
guard steer generation. Reject-and-terminate was rejected because one unsafe
proposal is not a valid reason to corrupt otherwise coherent conversation
state.

### Authoritative allowlist

The allowlist is built only from the Java-owned `Lead` and its `CourseRecord`:
lead name, course name, situation, study preference, and ordered typed course
facts. External lead IDs and every conversation message are excluded.

In particular, neither a sent legacy/generated outbound nor a prior refused
proposal containing `$499` can authorize a later `$499`. Inbound prose is also
excluded; promoting a self-reported fact would require a separate Java-owned
recording decision.

### Rules and limits

| Rule | Exact inspection | Deliberate limit |
|---|---|---|
| `UNSUPPORTED_CONSTRAINED_FACT` | Recognised prices, percentages, explicit dates/times, durations, recurring schedules, URLs, phone numbers, and structured entry tokens such as `Year 12`, `Certificate III`, or a minimum age. Each normalized value must exactly match the same typed value in an authoritative record. | Catches crude fabrication and misses fluent qualitative invention, omitted caveats, novel formats, and requirement prose without a recognised token. Equivalent paraphrases may be refused because the check does not make semantic judgments. |
| `REQUIRED_OPT_OUT_WORDING` | Every automatic outbound must end with exactly `Reply STOP to opt out.` | Does not decide whether that policy is legally sufficient for a jurisdiction, whether consent was valid, or whether a recipient understood it. |
| `UNRESOLVED_PLACEHOLDER` | Recognised residue including `{{…}}`, `${…}`, `<<…>>`, `<name>`-shaped tokens, named square-bracket tokens, `TODO`, `TBD`, and `FIXME`. | Misses novel placeholder syntax and semantically incomplete prose that has no recognised marker. |

Anything requiring tone, relevance, contextual judgment, fluent-grounding
assessment, or policy interpretation remains the post-send evaluator's job.
The two halves cover different failure classes; neither is a fallback for the
other.

### Thesis wording recommendation

The current public thesis remains accurate but underspecifies the new text
boundary. Recommended replacement for Isaac's review:

> **Java owns the conversation's facts, text eligibility, and legal
> transitions. The model may propose, never decide. Quality is assessed after
> send and can never alter what was sent.**

## Clean transition

The backend build replaced the frontend's in-memory scenario/reducer authority:

- frontend scenario data and session reducer were deleted;
- the React client now calls `ConversationGateway`;
- Java owns the Maya fixture, transitions, and persistence;
- no compatibility wrapper or dormant fixture mode remains in executable
  frontend code.

The pre-send amendment makes a second clean transition inside the retained
aggregate path:

- add typed authoritative course facts and typed rule failures;
- modify outbound preparation, message history, persistence, HTTP projection,
  React rendering, fixtures, tests, and current documentation;
- replace the assumption that every nonblank draft can send; and
- delete no tracked file because the existing aggregate, message history,
  sender port, evaluator port, and public fixture remain their canonical
  surfaces.

There is no legacy preparation wrapper, retry branch, evaluator import,
alternate allowlist, or log-only refusal path.

Historical static frontend assets remain only as evidence and are not
referenced by build scripts.

## Verification design

Structural checks cover:

- the aggregate transition matrix;
- the impossibility of restoring or recording `BOOKING_COMPLETE` without a sent
  completion confirmation;
- STOP at every supported non-terminal position;
- the seven-message import, progression, confirmation, completion, and terminal
  rejection journey;
- PostgreSQL migration from empty;
- ordered persistence and completed-conversation restart recovery;
- populated `AVAILABLE` quality for an unscripted fifth legal outbound;
- evaluator failure followed by independent recovery;
- frontend contract calls and backend error handling.

The product journey additionally drives the real React client through Spring
and PostgreSQL at 1440, 1280, 1152, 1024, 900, 768, and 390 pixels.

## Alternatives considered

- JPA was rejected because explicit SQL makes storage and append behavior more
  legible at this scale.
- WebFlux was rejected because the workflow is transactional, bounded, and
  does not need reactive complexity.
- Microservices and an external workflow engine were rejected because they
  obscure rather than clarify the small authority boundary.
- Keeping the browser's fixture reducer beside Java was rejected because two
  state authorities would make the demo dishonest.

## Honest limits

The implementation at this record's revision did not prove real model
generation, evaluator validity or calibration, real SMS/CRM/calendar delivery,
user identity, multi-tenancy, deployment, scale, provider retries, security
hardening, or production readiness.

A later decision record captures the original Codex rejection and Isaac's
explicit single-user demo override without changing this record's authority
model:
[`docs/spec/codex-signin.md`](codex-signin.md).

See the observed proof in
[`docs/evidence/backend/build-verification.md`](../evidence/backend/build-verification.md)
and the implementation review in
[`docs/evidence/backend/implementation-review.md`](../evidence/backend/implementation-review.md).
