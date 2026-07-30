# Backend design record

Date: 2026-07-29
Status: implemented

## Design thesis

Java owns the conversation's facts and legal transitions. A model boundary may
propose structured interpretation and draft content, but it cannot mutate
state, authorize a send, or persist. Evaluation is invoked separately, stored
with provenance, and cannot block, reverse, or rewrite delivery.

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
6. Acceptance of a course chat produces a confirmation with one enrolment link.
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
- delivery status, send mode, and outbound purpose;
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

## Deterministic adapters

The current `ConversationModelGateway`, evaluator, sender, clock, identifiers,
lead, and reply sequence are local fixtures. They make the full authority and
persistence path repeatable. The repository contains no credentials or
external model calls.

Evaluator turns one through four have hand-written local assessments. Every
later legal outbound receives a truthful generic six-signal result rather than
throwing because a fixture index is missing. Genuine evaluator failure remains
separate and still produces `UNAVAILABLE`.

These fixtures prove the shape of the boundary, not the quality or operational
behavior of a future integration.

## Clean transition

The backend build replaced the frontend's in-memory scenario/reducer authority:

- frontend scenario data and session reducer were deleted;
- the React client now calls `ConversationGateway`;
- Java owns the Maya fixture, transitions, and persistence;
- no compatibility wrapper or dormant fixture mode remains in executable
  frontend code.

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
and PostgreSQL at desktop and phone widths.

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

The implementation does not prove real model generation, evaluator validity or
calibration, real SMS/CRM/calendar delivery, user identity, multi-tenancy,
deployment, scale, provider retries, security hardening, or production
readiness.

See the observed proof in
[`docs/evidence/backend/build-verification.md`](../evidence/backend/build-verification.md)
and the implementation review in
[`docs/evidence/backend/implementation-review.md`](../evidence/backend/implementation-review.md).
