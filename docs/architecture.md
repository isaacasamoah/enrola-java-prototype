# Architecture

Enrola is a modular monolith with a React client. Its design is organized around
one authority rule: Java owns durable facts and legal transitions; generation
and evaluation can return proposals or observations but cannot change workflow
state directly. Java also decides whether proposed message text satisfies the
small deterministic rule set required before delivery.

## Runtime shape

```text
Browser
  |
  | JSON over /api
  v
Spring MVC controllers
  |
  v
LeadConversationService  <---- transaction boundary
  |
  +--> Conversation aggregate
  |      consent, opt-out, message order, send eligibility,
  |      outbound purpose, pre-send text rules, durable refusals,
  |      booking progress, terminal-state rejection
  |
  +--> ConversationRepository ----> JdbcConversationRepository ----> PostgreSQL
  +--> ConversationModelGateway -+-> deterministic local adapter (default)
  |                              `-> Codex App Server adapter (opt-in)
  +--> ConversationEvaluator -----> deterministic local evaluator
  +--> OutboundMessagePort --------> deterministic local sender
  `--> IdentifierSource / Clock ---> deterministic local fixtures
```

The Vite development server listens on port `4175` and proxies `/api` to Spring
Boot on port `4186` by default. `ENROLA_API_URL` may override only that
development proxy target for an isolated proof. The quickstart reaches
PostgreSQL over its Docker network; the test suite uses a dynamic Testcontainers
port. Application code sees only the configured JDBC connection string.

## Ownership

### Domain

`Conversation` is the aggregate and the only place that decides whether an
event is legal. It owns consent, STOP, conversation status, booking intent,
message ordering, outbound purpose, automatic-send eligibility, and evaluation
linkage.

Completion and its confirmation are the same act. `BOOKING_COMPLETE` is legal
only when the aggregate contains a sent `COMPLETE_BOOKING` outbound with a
provider receipt. The outbound purpose is durable so the same rule is checked
again when PostgreSQL state is restored.

The aggregate does not know about HTTP, SQL, React, or any provider protocol.

### Application

`LeadConversationService` coordinates one transaction at a time:

1. load or create the aggregate;
2. ask the model boundary for a structured proposal;
3. let the aggregate decide whether the proposal can become an outbound;
4. if refused, persist the proposed text and exact hard-rule failures while
   remaining `READY_TO_SEND`;
5. if accepted, cross the sender boundary and record the sent message and any
   transition it carries, including terminal booking acceptance;
6. persist the authoritative state; and
7. only after a send, invoke evaluation separately and append its snapshot if
   available.

The refusal path deliberately has no automatic regeneration loop. A refusal is
visible in the existing conversation history rather than hidden in logs, and
the model, sender, and evaluator gain no new authority from it.
Because completion is carried by its confirmation outbound, a refused
`COMPLETE_BOOKING` proposal leaves the booking offered and the conversation
ready for an explicitly corrected proposal.

Evaluation failure is deliberately non-authoritative. A sent message remains
sent and the legal conversation state remains unchanged. The projection marks
quality unavailable until a later successful evaluation appends a new snapshot.
The local deterministic evaluator has hand-written reads for outbounds one
through four and a generic populated six-signal fallback for any later legal
outbound, so a missing fixture is not mistaken for evaluator failure.

### Adapters

- Spring MVC translates HTTP requests and domain errors.
- `JdbcConversationRepository` maps the aggregate with explicit `JdbcClient`
  statements, ordered appends, and optimistic versions.
- Flyway owns the database schema.
- Local-demo adapters provide deterministic lead and course records, replies,
  message proposals, evaluator results, identifiers, and delivery.
- The Codex adapter supplies only message proposals. It owns one local
  App Server child and composes an engineering safety contract with the
  selected purpose section from the designer-owned conversation document.
  Codex owns managed ChatGPT account state and credentials. No domain,
  workflow, evaluator, or HTTP type depends on the App Server protocol.
- React renders only the backend projection and retains the conversation
  identifier in the URL so refresh and restart behavior are observable.

## Public contract

The reviewed HTTP description is
[`docs/spec/backend-contract/conversation-api.yaml`](spec/backend-contract/conversation-api.yaml).
The TypeScript view in
[`frontend/src/lib/conversationGateway.ts`](../frontend/src/lib/conversationGateway.ts)
is hand-checked against that contract and covered by focused tests.

Local-demo fixture routes are active only under the `local-demo` Spring profile.
They are test instruments, not proposed production interfaces.

Flyway migration V2 adds outbound purpose, constrained course facts, and typed
pre-send failure storage as one schema transition. It refuses to migrate a
legacy `BOOKING_COMPLETE` row produced by the old silent transition because no
migration can honestly manufacture the missing provider receipt.
Flyway migration V3 adds nullable `design_version` message provenance. Codex
proposals populate it before Java decides whether to send or refuse them;
deterministic and inbound messages leave it null.

## Generation selection

`ENROLA_GENERATION_PROVIDER=local` is the default and needs no ChatGPT account.
`ENROLA_GENERATION_PROVIDER=codex` explicitly selects the App Server adapter. When the
opt-in adapter is unavailable, the existing dependency error reaches HTTP and
the transaction rolls back; there is no silent deterministic fallback.

The Codex prompt is composed in this order:

1. unchanged engineering `baseInstructions`: bounded generator, no tools, one
   schema object;
2. the Java-owned engineering safety contract, including purpose semantics,
   factual boundaries, exact ending, length, and question count;
3. the shared `## Voice` guidance and only the Java-selected purpose section
   from `conversation-design/default.md`; and
4. the unchanged application-owned JSON data turn.

The safety contract explicitly governs any conflict. The design file is trusted
repository prose: a conversation designer owns its content, while reviewed
merge remains the trust gate. `ENROLA_CONVERSATION_DESIGN` may name a local
override for iteration. The Codex configuration reads and validates the complete
document during context startup, failing rather than silently omitting missing,
empty, duplicate, or unknown sections. The first-line version slug or SHA-256
fallback is persisted with every Codex proposal and exposed as
`messages[].designVersion`.

The deterministic adapter does not load or interpret conversation design. Its
current meeting-link fixture follows the same Java-owned `CourseRecord`, but
designer edits cannot change deterministic output.

The exact design and real proof are recorded in
[`docs/spec/codex-signin.md`](spec/codex-signin.md).

## Deliberate limits

The App Server adapter proves one local single-operator generation path and its
process-dead failure behavior. The accepted demo boundary does not prove
structural read isolation at `0.145.0`, calibration, multi-user identity or
account isolation, production supervision, deployment, retries, scale, or
delivery. Evaluation and sending remain local deterministic adapters.
