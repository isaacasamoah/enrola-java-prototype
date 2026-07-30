# Enrola backend

This directory contains the Java 21 and Spring Boot conversation service.

## Ownership

- `domain/Conversation` owns consent, STOP, legal state, booking progression,
  automatic-send eligibility, message-text hard rules, durable refusal history,
  outbound purpose, message invariants, and evaluation linkage.
- `application/LeadConversationService` owns transactional orchestration.
- `adapter/out/persistence/JdbcConversationRepository` maps the aggregate
  explicitly through Spring `JdbcClient`.
- `db/migration/` owns the PostgreSQL schema through Flyway.
- `adapter/out/localdemo/` supplies deterministic generation, sending,
  evaluation, identifiers, clock, Maya facts, and replies under the
  `local-demo` profile.
- `adapter/out/codex/` supplies explicit opt-in generation through the official
  local Codex App Server. Engineering owns the safety contract; the
  conversation designer owns the validated, purpose-keyed Markdown guidance.
  It implements only `ConversationModelGateway`; managed account state and
  credentials remain owned by Codex.
- `adapter/in/http/LocalDemoController` exposes profile-bound fixture drivers.
  Generic import and conversation queries remain separate.

Evaluation failure is non-authoritative: a sent message remains sent, the
conversation remains in its legal state, and `qualityStatus` becomes
`UNAVAILABLE`. A later successful local re-evaluation appends a snapshot rather
than rewriting the sent message or an earlier evaluation.

Completion and its confirmation are the same act. A booking cannot be recorded
as accepted unless the confirming message was sent with a provider receipt.
Outbound purpose is persisted so restart recovery can enforce that invariant.
Migration V2 fails closed if it encounters a legacy silent completion; it does
not invent a receipt or confirmation for a message that was never sent.

Pre-send refusal is authoritative and separate from evaluation. The aggregate
checks a proposed body against Java-owned lead/course facts and exact messaging
policy. A failed proposal is recorded as a `REFUSED` outbound with typed
reasons, the sender and evaluator are not called, and the conversation remains
`READY_TO_SEND`. This applies to a `COMPLETE_BOOKING` confirmation too: a
refused confirmation leaves the booking offered, not accepted. There is no
automatic retry or terminal transition.

## Checks

Run the repository-root backend command in [`README.md`](../README.md). The
Testcontainers suite uses PostgreSQL 15 and covers:

- pure aggregate transition invariants;
- generic import and local-demo HTTP contracts;
- the seven-message Maya transcript and scores `84 → 89 → 93 → 92`;
- a generic six-signal fallback for any legal outbound after the four
  hand-written evaluation turns;
- exact STOP behavior at every supported conversation position;
- evaluator failure isolation;
- unsupported-fact, opt-out-wording, and placeholder refusal before send;
- refusal and persistence of an unsupported fact returned through the Codex
  gateway, with zero sender attempts;
- Codex-mode boot failure for malformed conversation design;
- selected-purpose prompt composition after the governing safety contract;
- durable and projected `designVersion` on sent and refused Codex proposals;
- refusal of the obsolete enrolment URL after the authoritative course fact
  moves to the course-chat meeting URL;
- refusal of an unsafe completion confirmation without booking completion;
- generated conversation text never entering the factual allowlist;
- durable completed and refused recovery after restart;
- Flyway V1 through V3 migration from an empty database;
- recovery in a fresh Spring application context.

The Maven test container receives the Docker socket only to create and clean up
its isolated PostgreSQL containers. The application has no Docker API access.

## Deliberate limits

The deterministic model and evaluator remain the default local implementations.
They do not read the designer-owned conversation document; their message
provenance therefore has no `designVersion`.
The opt-in Codex adapter is accepted only for one user on their own machine and
account. It proves one complete local generation path, not structural read
isolation at `0.145.0`, calibrated model behavior, multi-user identity,
production supervision, deployment, or scale. The repository contains no Enrola-owned
credential or API-key path. Real SMS/CRM providers and production policy are
not implemented. `ENROLA_CODEX_WORKING_DIRECTORY` should name a fresh empty
purpose-owned directory for both the managed-login helper and the running
backend; this narrows the demo boundary but does not prove structural read
isolation.

See [`docs/spec/codex-signin.md`](../docs/spec/codex-signin.md) for the original
rejection, explicit demo override, fail-closed contract, and accepted residual
risk.
