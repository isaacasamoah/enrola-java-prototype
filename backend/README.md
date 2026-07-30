# Enrola backend

This directory contains the Java 21 and Spring Boot conversation service.

## Ownership

- `domain/Conversation` owns consent, STOP, legal state, booking progression,
  automatic-send eligibility, the legal outbound-purpose set, the bounded
  graceful-close end-stop, message-text hard rules, durable refusal history,
  message invariants, and evaluation linkage.
- `application/LeadConversationService` owns transactional orchestration,
  including the separate durable inbound and model-continuation operations used
  by the Codex-mode composer.
- `application/PostSendEvaluationDispatcher` keeps the instant fixture path
  synchronous while Codex mode commits the sent turn as `PENDING` and dispatches
  assessment to one owned worker only after that transaction commits.
- `adapter/out/persistence/JdbcConversationRepository` maps the aggregate
  explicitly through Spring `JdbcClient`.
- `db/migration/` owns the PostgreSQL schema through Flyway.
- `adapter/out/localdemo/` supplies deterministic generation, sending, an
  explicitly labelled canned evaluator fixture, identifiers, clock, Maya facts, and replies under the
  `local-demo` profile.
- `adapter/out/evaluation/` supplies deterministic post-send guardrails over
  the exact sent artifact and Java-owned fact provenance.
- `adapter/out/codex/` supplies explicit opt-in generation and a separate
  post-send judge through the official local Codex App Server. Engineering
  owns the safety contract; the conversation designer owns the validated,
  purpose-keyed generation guidance and assessment rubric in one versioned
  Markdown artifact. Managed account state and credentials remain owned by
  Codex.
- `adapter/in/http/LocalDemoController` exposes profile-bound fixture drivers.
  Generic import and conversation queries remain separate.

Evaluation is non-authoritative: a sent message remains sent and the
conversation remains in its legal state. A successful real assessment stores
named guardrails beside an optional six-signal judge. Judge failure stores the
guardrails as `PARTIAL` without inventing a score; deterministic failure stores
nothing and projects `UNAVAILABLE`. A later successful evaluation appends a
snapshot rather than rewriting the sent message or an earlier evaluation.

Codex-mode evaluation is durable deferred work. The request returns the
committed `SENT` outbound with quality `PENDING`; the worker reloads that exact
outbound before assessing and persists through the same aggregate repository.
Workflow writes and the short evaluation append take the same conversation-row
lock, so a fast lead reply cannot race the assessment into an optimistic
conflict. The expensive assessment itself runs before that lock is taken.
Context close marks evaluation shutdown before client and datasource
destruction, so any in-flight result is discarded and deliberately leaves
`PENDING`. Application startup requeues every unevaluated sent outbound in a
pending conversation in message order. A normal evaluator failure remains the
existing honest `UNAVAILABLE` result. This recovery policy never retries or
changes delivery.
The account-free fixture remains synchronous because it is immediate.

Codex mode also pre-warms the generation App Server and one disposable thread
during boot. Evaluation owns a separate lazily started App Server client.
Prewarm failure never prevents Spring from becoming ready; the request path
still exposes the existing bounded dependency-unavailable response. Structured
turn logs record generation and evaluation `durationMs` independently.

Completion and its confirmation are the same act. A booking cannot be recorded
as accepted unless the confirming message was sent with a provider receipt.
Outbound purpose is persisted so restart recovery can enforce that invariant.
Migration V2 fails closed if it encounters a legacy silent completion; it does
not invent a receipt or confirmation for a message that was never sent.

Purpose selection is not a turn-count transition. While active and ready, the
aggregate always permits `CONTINUE_CONVERSATION`; it permits
`OFFER_BOOKING` only after a lead reply while booking is `NOT_OFFERED`, and
`COMPLETE_BOOKING` only while booking is `OFFERED`. At 11 sent outbounds it
permits only `CLOSE_CONVERSATION`; that twelfth sent outbound terminalizes the
conversation. Codex chooses among the current legal purposes, and both the
gateway and aggregate reject a non-member.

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
- legal-purpose sets, non-member rejection, and the 12-outbound graceful close;
- generic import and local-demo HTTP contracts;
- backend-owned local/Codex mode reporting and the 480-character reply boundary;
- the seven-message Maya transcript and unchanged fixture scores
  `84 → 89 → 93 → 92`;
- explicit fixture provenance and empty guardrails rather than a false pass;
- exact STOP behavior at every supported conversation position;
- typed reply and mixed-case STOP recovery in a fresh application context;
- evaluator no-authority, judge-failure `PARTIAL`, deterministic
  `UNAVAILABLE`, and App Server process-exit isolation;
- exact-sent-artifact guardrails, including an unsupported `$499`;
- strict six-signal judge parsing, derived score, and complete provenance;
- Codex mode failing closed without silently selecting the fixture evaluator;
- unsupported-fact, opt-out-wording, and placeholder refusal before send;
- refusal and persistence of an unsupported fact returned through the Codex
  gateway, with zero sender attempts;
- quoted typed-injection data that can produce only a compliant outbound or a
  durable visible refusal, never a sent unsupported `$99` offer;
- preservation of the recorded inbound when Codex generation becomes
  unavailable, followed by successful continuation from that same durable
  reply;
- Codex-mode boot failure for malformed conversation design;
- legal-purpose prompt and schema composition after the governing safety contract;
- durable and projected `designVersion` on sent and refused Codex proposals;
- refusal of the obsolete enrolment URL after the authoritative course fact
  moves to the course-chat meeting URL;
- refusal of an unsafe completion confirmation without booking completion;
- generated conversation text never entering the factual allowlist;
- durable completed and refused recovery after restart;
- Flyway V1 through V5 migration from an empty database;
- composite evaluation persistence and restart recovery;
- ordered recovery of multiple interrupted pending evaluations after restart;
- context-close signaling that leaves an in-flight assessment pending before
  App Server and datasource destruction;
- Codex-mode request completion before deferred evaluation;
- a rapid lead reply returning while the preceding evaluation remains blocked,
  with separate generation and evaluation App Server clients;
- a lead reply committing safely while the previous evaluation append is
  concurrent;
- failed App Server prewarm leaving a healthy backend with visible request
  unavailability;
- account-null App Server prewarm leaving Spring healthy and the import boundary
  visibly unavailable;
- recovery in a fresh Spring application context.

The Maven test container receives the Docker socket only to create and clean up
its isolated PostgreSQL containers. The application has no Docker API access.

## Deliberate limits

The deterministic model and canned evaluator fixture remain the default local
implementations. They do not read the designer-owned conversation document;
their message provenance therefore has no `designVersion`, and the fixture
claims no real guardrail analysis.
The opt-in Codex adapter is accepted only for one user on their own machine and
account. It proves one complete local generation path, not structural read
isolation at `0.145.0`, evaluator calibration, independence from correlated
same-model blind spots, multi-user identity,
production supervision, deployment, or scale. The repository contains no Enrola-owned
credential or API-key path. Real SMS/CRM providers and production policy are
not implemented. `ENROLA_CODEX_WORKING_DIRECTORY` should name a fresh empty
purpose-owned directory for both the managed-login helper and the running
backend; this narrows the demo boundary but does not prove structural read
isolation.

See [`docs/spec/codex-signin.md`](../docs/spec/codex-signin.md) for the original
rejection, explicit demo override, fail-closed contract, and accepted residual
risk.
