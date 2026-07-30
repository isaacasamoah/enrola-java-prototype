# Enrola backend

This directory contains the Java 21 and Spring Boot conversation service.

## Ownership

- `domain/Conversation` owns consent, STOP, legal state, booking progression,
  automatic-send eligibility, outbound purpose, message invariants, and
  evaluation linkage.
- `application/LeadConversationService` owns transactional orchestration.
- `adapter/out/persistence/JdbcConversationRepository` maps the aggregate
  explicitly through Spring `JdbcClient`.
- `db/migration/` owns the PostgreSQL schema through Flyway.
- `adapter/out/localdemo/` supplies deterministic generation, sending,
  evaluation, identifiers, clock, Maya facts, and replies under the
  `local-demo` profile.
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
- Flyway migration from an empty database;
- recovery in a fresh Spring application context.

The Maven test container receives the Docker socket only to create and clean up
its isolated PostgreSQL containers. The application has no Docker API access.

## Deliberate limits

The model and evaluator boundaries have deterministic local implementations
only. The repository contains no credentials or external model calls. Real
SMS/CRM providers, user identity, deployment, and production policy are not
implemented.
