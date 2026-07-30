# Enrola backend

This directory contains the Java 21 and Spring Boot conversation service.

## Ownership

- `domain/Conversation` owns consent, STOP, legal state, booking progression,
  automatic-send eligibility, message-text hard rules, durable refusal history,
  message invariants, and evaluation linkage.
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

Pre-send refusal is authoritative and separate from evaluation. The aggregate
checks a proposed body against Java-owned lead/course facts and exact messaging
policy. A failed proposal is recorded as a `REFUSED` outbound with typed
reasons, the sender and evaluator are not called, and the conversation remains
`READY_TO_SEND`. There is no automatic retry or terminal transition.

## Checks

Run the repository-root backend command in [`README.md`](../README.md). The
Testcontainers suite uses PostgreSQL 15 and covers:

- pure aggregate transition invariants;
- generic import and local-demo HTTP contracts;
- the Maya transcript and scores `84 → 89 → 93`;
- exact STOP behavior at every supported conversation position;
- evaluator failure isolation;
- unsupported-fact, opt-out-wording, and placeholder refusal before send;
- generated conversation text never entering the factual allowlist;
- durable refusal recovery after restart;
- Flyway migration from an empty database;
- recovery in a fresh Spring application context.

The Maven test container receives the Docker socket only to create and clean up
its isolated PostgreSQL containers. The application has no Docker API access.

## Deliberate limits

The model and evaluator boundaries have deterministic local implementations
only. The repository contains no credentials or external model calls. Real
SMS/CRM providers, user identity, deployment, and production policy are not
implemented.
