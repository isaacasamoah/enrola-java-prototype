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
  |      legal purpose set, bounded graceful close,
  |      pre-send text rules, durable refusals,
  |      booking progress, terminal-state rejection
  |
  +--> ConversationRepository ----> JdbcConversationRepository ----> PostgreSQL
  +--> ConversationModelGateway -+-> deterministic local adapter (default)
  |                              `-> Codex App Server adapter (opt-in)
  +--> ConversationEvaluator -+---> labelled fixture evaluator (default)
  |                           `---> deterministic guardrails + Codex judge
  +--> PostSendEvaluationDispatcher
  |      +-------------------------> synchronous fixture path
  |      `-------------------------> after-commit Codex worker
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
message ordering, the legal outbound-purpose set, automatic-send eligibility,
the 12-outbound end-stop, and evaluation linkage.

While active and ready, continued conversation is legal. A first booking offer
becomes legal after a lead reply; completion becomes legal after a sent offer.
At 11 sent outbounds, those normal purposes disappear and only one graceful
close is legal. Sending it reaches the aggregate cap and terminal `CLOSED`
state. This preserves a generous conversation window without allowing Codex
mode to wander indefinitely.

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
7. only after a send, dispatch evaluation separately. The fixture adapter
   assesses synchronously; Codex mode returns the committed `SENT` turn as
   `PENDING` and evaluates it outside the request transaction.

The refusal path deliberately has no automatic regeneration loop. A refusal is
visible in the existing conversation history rather than hidden in logs, and
the model, sender, and evaluator gain no new authority from it.
Because completion is carried by its confirmation outbound, a refused
`COMPLETE_BOOKING` proposal leaves the booking offered and the conversation
ready for an explicitly corrected proposal.

Evaluation is deliberately non-authoritative. A sent message remains sent and
the legal conversation state remains unchanged. The real adapter first runs
deterministic guardrails over the exact sent artifact and Java-owned fact
provenance, then asks a fresh observation-only judge task to assess six
qualitative dimensions. Judge failure preserves the guardrails in a `PARTIAL`
snapshot with no score. Deterministic failure produces no snapshot and projects
`UNAVAILABLE`. Neither state can veto, retry, regenerate, authorize, or reverse
a send. The account-free fixture is a separate adapter with exact canned scores
and empty guardrails, so it cannot be mistaken for real analysis.

The Codex dispatcher registers its queue action only after the send transaction
commits. Its single owned worker reloads the exact `SENT` outbound, observes it,
and appends the composite snapshot through a new transaction. Workflow
mutations and this short append lock the same conversation row, while the slow
assessment remains outside the lock.
That prevents a fast reply from losing an optimistic race with evaluation.
Completion for an older outbound cannot replace the `PENDING` state of a newer
outbound. On graceful shutdown, the context-close marker prevents in-flight
assessment output from entering persistence and the durable row remains
`PENDING`; startup queries all unevaluated sent outbounds belonging to pending
conversations and requeues them in message order. Normal evaluator failure
still converges to `UNAVAILABLE`, while judge-only failure remains `PARTIAL`.

### Adapters

- Spring MVC translates HTTP requests and domain errors.
- `JdbcConversationRepository` maps the aggregate with explicit `JdbcClient`
  statements, ordered appends, and optimistic versions.
- Flyway owns the database schema.
- Local-demo adapters provide deterministic lead and course records, replies,
  message proposals, canned evaluator results, identifiers, and delivery.
- The deterministic evaluation adapter compares constrained values only with
  provenance-bearing Java lead/course facts and applies the versioned message
  policy. Generated and inbound transcript text never expands that authority.
- The Codex adapter owns two local App Server children with independent
  synchronized transports. The prewarmed generation lane composes an
  engineering safety contract with every currently legal purpose section, then
  asks the model to choose one member. The lazily started evaluation lane
  composes the designer-owned assessment rubric into a fresh read-only judge
  thread. A slow judge therefore cannot hold the next generation request behind
  its transport monitor. Both lanes use the same managed ChatGPT account,
  selected model, design, and protocol. No domain, workflow, persistence, or
  HTTP type depends on the App Server protocol.
- Codex startup pre-warms the generation App Server, account/quota preflight,
  and a disposable thread. Prewarm never creates an Enrola conversation.
  Failure is logged without crashing boot, leaving requests to expose the
  existing dependency-unavailable boundary.
- Context close marks evaluation shutdown before App Server or datasource
  destruction. That marker is serialized with the worker's short persistence
  step, so a judge result returned because its process is closing cannot become
  a terminal assessment. The sent turn remains `PENDING` for startup recovery.
- React renders only the backend projection and retains the conversation
  identifier in the URL so refresh and restart behavior are observable. While
  the newest sent outbound is `PENDING`, React polls the projection and renders
  an explicit **Assessing…** state without a score.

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
Flyway migration V4 changes evaluations to one composite: ordered guardrail
rows plus an all-present or all-absent judge group. Existing fixture snapshots
migrate as available judge results; no history is re-scored.
Flyway migration V5 expands the persisted outbound-purpose constraint for the
aggregate-owned graceful close; it changes no prior message or status.

## Generation selection

`ENROLA_GENERATION_PROVIDER=local` is the default and needs no ChatGPT account.
`ENROLA_GENERATION_PROVIDER=codex` explicitly selects the App Server adapter. When the
opt-in adapter is unavailable, the existing dependency error reaches HTTP and
the transaction rolls back; there is no silent deterministic fallback.

The Codex generation prompt is composed in this order:

1. unchanged engineering `baseInstructions`: bounded generator, no tools, one
   schema object;
2. the Java-owned engineering safety contract, including the supplied
   legal-purpose set, purpose semantics, factual boundaries, exact ending,
   length, and question count;
3. the shared `## Voice` guidance and every currently legal purpose section
   from `conversation-design/default.md`; and
4. the unchanged application-owned JSON data turn.

The schema enum is exactly the aggregate's legal set. The model reads the
conversation and selects which member fits; the gateway validates membership
again before returning the proposal, and the aggregate validates it once more
before preparation.

The safety contract explicitly governs any conflict. The design file is trusted
repository prose: a conversation designer owns its content, while reviewed
merge remains the trust gate. `ENROLA_CONVERSATION_DESIGN` may name a local
override for iteration. The Codex configuration reads and validates the complete
document during context startup, failing rather than silently omitting missing,
empty, duplicate, or unknown sections, including the assessment rubric. The
first-line version slug or SHA-256
fallback is persisted with every Codex proposal and exposed as
`messages[].designVersion`.

After a send, the request returns the committed pending projection. The real
evaluator then starts another ephemeral read-only thread
using the same selected model, account, quota, and protocol through its own
App Server process and transport. It
receives only canonical lead/course facts, state, ordered transcript through
the assessed outbound, its purpose, and the trusted assessment rubric. It does
not receive generator drafts or reasoning and it has no send authority. This
is task and structural independence, not model independence. Snapshot
provenance records the guardrail, design, rubric, prompt, model, and reasoning
effort versions. A guardrail verdict is always rendered beside—not folded
into—the rounded six-signal judge score.

The application emits one structured duration log for generation and a
separate duration log for post-send evaluation. They share the conversation
identifier, and the evaluation entry also names the outbound message.

The deterministic adapter does not load or interpret conversation design. Its
current meeting-link fixture follows the same Java-owned `CourseRecord`, but
designer edits cannot change deterministic output.

The exact design and real proof are recorded in
[`docs/spec/codex-signin.md`](spec/codex-signin.md).

## Deliberate limits

The App Server adapter proves one local single-operator generation path and one
separate post-send evaluation path plus bounded process-dead behavior. The accepted demo
boundary does not prove structural read isolation at `0.145.0`, evaluator
validity or calibration, independence from correlated same-model blind spots,
multi-user identity or account isolation, production supervision, deployment,
retries, scale, or delivery. Sending remains a local deterministic adapter.
