# Enrola conversation backend

This directory contains the approved deterministic Java 21 and Spring Boot 4.1
Build.

## Ownership

- `domain/Conversation` owns consent, STOP, legal state, booking progression,
  automatic-send eligibility, message invariants, and evaluation linkage.
- `application/LeadConversationService` owns transactional orchestration.
- `adapter/out/persistence/JdbcConversationRepository` maps the aggregate
  explicitly through Spring `JdbcClient`.
- `db/migration/` owns the PostgreSQL schema through Flyway.
- `adapter/out/localdemo/` provides the deterministic generator, sender,
  evaluator, identifiers, clock, Maya facts, and replies only under the
  `local-demo` profile.
- `adapter/in/http/LocalDemoController` exposes only profile-bound fixture
  drivers. The generic import and conversation query remain separate.

Evaluation failure is deliberately non-authoritative: a sent message remains
sent, the conversation remains in its legal state, and `qualityStatus` becomes
`UNAVAILABLE`. A later successful local-demo re-evaluation appends a new
snapshot rather than rewriting the sent message or an earlier evaluation.

## Checks

Run the full Maven suite through the repository-root command in `README.md`.
It uses Testcontainers with PostgreSQL 15 and proves:

- pure aggregate transition invariants;
- generic import and local-demo HTTP contracts;
- the approved Maya transcript and scores `84 → 89 → 93`;
- exact STOP behavior at every supported conversation position;
- evaluator failure isolation;
- Flyway migration from an empty database;
- state recovery in a fresh Spring application context.

The Maven test container needs the Docker socket only to create and clean up its
isolated PostgreSQL containers. The application itself has no Docker API access.

## Not implemented

No real model, OAuth/device login, App Server adapter, SMS/CRM provider,
authentication, deployment, or production policy exists here. The only model
implementations are deterministic and application code has no token-shaped
contract.
