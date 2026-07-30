# Architecture

Enrola is a modular monolith with a React client. Its design is organized around
one authority rule: Java owns durable facts and legal transitions; generation
and evaluation can return proposals or observations but cannot change workflow
state directly.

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
  |      outbound purpose, booking progress, terminal-state rejection
  |
  +--> ConversationRepository ----> JdbcConversationRepository ----> PostgreSQL
  +--> ConversationModelGateway --> LocalDemoScenario
  +--> ConversationEvaluator -----> deterministic local evaluator
  +--> OutboundMessagePort --------> deterministic local sender
  `--> IdentifierSource / Clock ---> deterministic local fixtures
```

The Vite development server listens on port `4175` and proxies `/api` to Spring
Boot on port `4186`. The quickstart reaches PostgreSQL over its Docker network;
the test suite uses a dynamic Testcontainers port. Application code sees only
the configured JDBC connection string.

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
4. cross the sender boundary;
5. record the sent outbound and any transition it carries, including terminal
   booking acceptance;
6. persist the authoritative state;
7. invoke evaluation separately and append its snapshot if available.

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
- Local-demo adapters provide deterministic lead facts, replies, message
  proposals, evaluator results, identifiers, and delivery.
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

Flyway migration V2 records outbound purpose. It refuses to migrate a legacy
`BOOKING_COMPLETE` row produced by the old silent transition because no
migration can honestly manufacture the missing provider receipt.

## Deliberate limits

The current adapters are local and deterministic. The architecture leaves
interfaces where real generation, evaluation, and delivery could later attach,
but this repository makes no claim that those integrations, their quality, or
their operational behavior have been built or proved.
