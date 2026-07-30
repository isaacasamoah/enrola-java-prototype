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
Boot on port `4186` by default. `ENROLA_BACKEND_URL` may override only that
development proxy target for an isolated proof. The quickstart reaches
PostgreSQL over its Docker network; the test suite uses a dynamic Testcontainers
port. Application code sees only the configured JDBC connection string.

## Ownership

### Domain

`Conversation` is the aggregate and the only place that decides whether an
event is legal. It owns consent, STOP, conversation status, booking intent,
message ordering, automatic-send eligibility, and evaluation linkage.

The aggregate does not know about HTTP, SQL, React, or any provider protocol.

### Application

`LeadConversationService` coordinates one transaction at a time:

1. load or create the aggregate;
2. ask the model boundary for a structured proposal;
3. let the aggregate decide whether the proposal can become an outbound;
4. cross the sender boundary;
5. persist the authoritative state;
6. invoke evaluation separately and append its snapshot if available.

Evaluation failure is deliberately non-authoritative. A sent message remains
sent and the legal conversation state remains unchanged. The projection marks
quality unavailable until a later successful evaluation appends a new snapshot.

### Adapters

- Spring MVC translates HTTP requests and domain errors.
- `JdbcConversationRepository` maps the aggregate with explicit `JdbcClient`
  statements, ordered appends, and optimistic versions.
- Flyway owns the database schema.
- Local-demo adapters provide deterministic lead facts, replies, message
  proposals, evaluator results, identifiers, and delivery.
- The proposed Codex adapter supplies only message proposals. It owns one local
  App Server child while Codex owns managed ChatGPT account state and
  credentials. No domain, workflow, persistence, evaluator, or HTTP type
  depends on Codex.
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

## Generation selection

`ENROLA_GENERATION_PROVIDER=local` is the default and needs no ChatGPT account.
`ENROLA_GENERATION_PROVIDER=codex` selects the Human-Spec-Gate adapter. When the
opt-in adapter is unavailable, the existing dependency error reaches HTTP and
the transaction rolls back; there is no silent deterministic fallback.

The exact design and real proof are recorded in
[`docs/spec/codex-signin.md`](spec/codex-signin.md).

## Deliberate limits

The App Server spike proves one local single-operator generation path and its
process-dead failure behavior. It does not prove calibration, multi-user
identity or account isolation, production supervision, deployment, retries,
scale, or delivery. Evaluation and sending remain local deterministic adapters.
