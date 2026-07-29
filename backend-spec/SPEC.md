# Enrola Java/Spring Boot backend Spec

Date: 2026-07-29
Author: Codex goal side quest
Status: approved at Spec Gate; deterministic Build verified for the Test Gate
Governing brief:
`/Users/isaac/Documents/Codex/2026-07-28/realtime-voice-chat/work/enrola-java-backend-spec-brief.md`
Approved client Spec:
`/Users/isaac/Documents/Codex/2026-07-28/enrola-java-prototype/SPEC.md`

## Decision and recommendation

**Decision to settle:** Is Java with Spring Boot a clean, understandable
foundation for this bounded agentic lead-conversation flow, while preserving
rapid iteration and a credible path to model-backed generation and ongoing
evaluation?

**Recommendation:** yes. Use Java 21 and Spring Boot 4.1 as one modular
monolith, with a pure conversation aggregate, thin Spring MVC HTTP adapter,
explicit application ports, PostgreSQL persistence through `JdbcClient`, and
separate generator and evaluator boundaries. Keep the approved React
application as the experience layer. Keep the initial Build deterministic and
local; a later, separately authorised model adapter may talk only to the
official local Codex App Server over its documented stdio JSON-RPC transport.

This recommendation is deliberately small. It does not introduce
microservices, a workflow engine, a message broker, a rules framework, an
approval queue, or a compliance console.

## Intent reflection

### Intended outcome

Add a small, credible Java backend behind the approved Enrola conversation
demo. A mocked CRM lead enters the service, Java owns the durable facts and
legal conversation transitions, eligible outbound messages send
automatically, replies move the lead toward a short course chat, and quality
updates remain visibly and structurally separate from generation.

### Desired experience and taste

The product should still feel like the approved frontend: one lead, one warm
conversation, one obvious next moment, and a calm independent quality read.
The backend should make that experience trustworthy without exposing backend
machinery to the interviewer. Java should read as a concise source of domain
clarity, not as enterprise ceremony.

### Priorities

1. Java—not a model or browser—owns state, legal transitions, send eligibility,
   consent, opt-out, and persistence boundaries.
2. Eligible outbound messages send automatically. There is no normal-path
   approve-and-send state or endpoint.
3. Preserve the approved Maya scenario and its exact conversation-quality
   shape across the HTTP boundary.
4. Make generation replaceable and model-backed later without letting
   application code handle ChatGPT OAuth tokens or private endpoints.
5. Make evaluation a separately versioned component and evidence stream, not a
   score emitted by the generator.
6. Keep local change-and-test cycles fast through pure domain tests,
   deterministic ports, and one full-context HTTP scenario.

### Hard boundaries

- Stop at the Human Spec Gate. This document does not authorise Build.
- No real model call, CRM, SMS provider, authentication, multi-tenancy,
  billing, deployment, or production service.
- No OAuth token may be copied, read, stored, exposed, or logged.
- No undocumented private ChatGPT endpoint may be called.
- Future local OpenAI access goes only through the official local Codex App
  Server with managed ChatGPT device-code authentication.
- Active consent and immediate opt-out are the only hard policy facts.
- Quality assessment cannot control conversation transitions or message
  sending.
- The approved frontend remains unchanged during this Spec.

### Non-goals

Production messaging guarantees, provider retries, an outbox, regulatory policy
logic, user accounts, real booking/calendar integration, prompt tuning, model
selection, evaluation validity, scale testing, observability infrastructure,
or release/deployment work.

### Human decision

At the Spec Gate Isaac decides whether this architecture is clean and
understandable enough to approve a backend Build, or whether the domain,
contract, proof, or Java/TypeScript tradeoff needs focused rework. Approval
would still not authorise a real model, SMS/CRM integration, or deployment.

## Current-state research

### Repository and approved client

Observed baseline revision:
`52abfce5c3549b333887de67515261c10b924d83`
(`Build Enrola conversation demo`).

The local repository has one commit, no remote, and no project
`CLAUDE.md`. The governing brief and supplied `AGENTS.md` therefore own this
task. The working branch is `codex/enrola-java-backend-spec`.

The approved React client currently owns all runtime data and legal progression:

- `src/data/scenario.ts` contains Maya, three outbound turns, three inbound
  replies, scores `84 → 89 → 93`, six named signals, summaries, and
  explanations.
- `src/lib/session.ts` owns `imported`, `completedStages`, and
  `isWaitingForReply`, plus import/send/reply transitions.
- `src/App.tsx` keeps messages in browser memory, marks every outbound
  `Sent automatically`, waits 450 ms for each fixture reply, and renders the
  separately labelled quality panel.
- `tests/browser-proof.mjs` proves the complete deterministic flow at desktop
  and phone widths.

The frontend has no network client, persistence, model auth, Java, CRM, or SMS
code. Refresh resets it. The root `SPEC.md` and `spec.html` are approved client
artifacts and remain untouched.

### Current official platform facts

Research was refreshed on 2026-07-29:

- [Spring Boot 4.1.0](https://spring.io/blog/2026/06/10/spring-boot-4/)
  is a current stable release. Its
  [system requirements](https://docs.spring.io/spring-boot/system-requirements.html)
  support Java 17 through Java 26. Java 21 is selected as the conservative LTS
  language target.
- Spring Boot’s
  [build-system guidance](https://docs.spring.io/spring-boot/reference/using/build-systems.html)
  recommends Maven or Gradle and manages coherent dependency versions. Maven is
  selected because the exercise is small, familiar in interviews, and needs no
  custom build logic.
- Spring Boot provides a separate MVC starter and MVC test starter in 4.1.
  Full-context `MockMvc` testing is a documented path in
  [Spring Boot application testing](https://docs.spring.io/spring-boot/reference/testing/spring-boot-applications.html).
- Spring Boot supports direct SQL access through
  [`JdbcClient`](https://docs.spring.io/spring-boot/reference/data/sql.html)
  as well as ORMs. Direct JDBC is selected because messages and evaluation
  snapshots are append-oriented and the aggregate should remain independent of
  persistence annotations.
- Java 21 provides permanent records, sealed classes, record patterns, and
  pattern matching for `switch`; the
  [Java 21 language summary](https://docs.oracle.com/en/java/javase/21/language/java-language-changes-summary.html)
  supports concise immutable DTOs and explicit closed transition vocabularies.
- The current official
  [Codex App Server manual](https://learn.chatgpt.com/docs/app-server.md)
  documents stdio JSONL as the default local transport, requires the
  `initialize`/`initialized` handshake, supports output schemas for turns, and
  exposes managed `chatgptDeviceCode` login. Codex owns and refreshes managed
  ChatGPT tokens. The external-token mode is experimental and is explicitly
  excluded here. WebSocket transport is experimental and unsupported, so the
  proposed local Java adapter uses stdio rather than WebSocket.

## Material claims and evidence map

| Claim | Protects | Direct evidence | Status |
| --- | --- | --- | --- |
| **Central:** Java 21 and Spring Boot can express this bounded agentic flow as a small, readable domain/application/adapter slice without hiding the conversation behind framework machinery. | Decision to settle | The real React client drove the Spring MVC/PostgreSQL Build from import through booking and opt-out; 11 backend tests exercised the same ownership boundaries. | **PROVED for the deterministic PostgreSQL Build** |
| The model can suggest an interpretation and draft but cannot bypass Java’s consent, state, or booking rules. | State integrity | Aggregate methods reject illegal send, reply, opt-out, evaluation, and booking transitions; HTTP proof rejects a post-completion reply. | **PROVED structurally; real model unproved** |
| Every eligible outbound crosses the sender port automatically and no approval state exists. | Product authority | The browser showed import immediately producing a sent automatic outbound and the two eligible follow-ups sending without an approval control; automated desktop and phone journeys corroborated it. | **PROVED end to end for the deterministic sender** |
| STOP immediately terminates eligibility before a model call can create another outbound. | Hard policy fact | The local provider boundary accepted trimmed case-insensitive STOP; React then showed `Opted out`, no continuation control, and the same terminal state after a Spring restart. | **PROVED end to end for the exact STOP rule** |
| The React client can render lead, thread, booking, consent, and quality from one stable projection without owning legal transitions. | Approved client contract | The real client rendered the Java projection through completion at desktop and phone widths, restored it on refresh/restart, and retained only the durable conversation locator in the URL. | **PROVED end to end for the deterministic Build** |
| Quality is independently represented from generation and can evolve without owning the workflow. | Evaluation integrity | With only the evaluator fixture failing, React kept both sent outbounds and showed quality unavailable with no score; after evaluator recovery, a new linked snapshot appeared without rewriting either message. | **PROVED for independence and failure isolation; evaluator validity unproved** |
| A future local model adapter can respect the official App Server auth boundary without application token handling. | Credential boundary | Current official protocol research and explicit adapter contract. | **PROPOSED; no model/auth call made** |
| Durable SQL state can replace the in-memory repository without changing the domain or client contract. | Persistence and iteration | Flyway migrated an empty PostgreSQL database; explicit `JdbcClient` persisted the aggregate; fresh contexts and a manually restarted Spring process restored completed and opted-out conversations unchanged. | **PROVED for local PostgreSQL and Spring restart** |

The Build observations, commands, limitations, and immutable tested revision
are recorded in `backend-spec/evidence/build-verification.md`. Real generation,
evaluator validity, external delivery, authentication, and deployment remain
outside this evidence and outside the approved Build.

## Clean Cut contract

### Verdict

**TRANSITION.** The Java backend is additive as a directory, but the intended
Build replaces the browser-owned scenario data and legal session transitions
with backend-owned durable state. Treating the overall work as merely additive
would leave two authorities alive.

The Spec-stage proof itself is additive at `backend/`; it changes no approved
frontend file.

### Add in Build

- `backend/pom.xml` with Java 21, Spring Boot MVC, JDBC, PostgreSQL driver,
  Flyway, validation, and focused test dependencies.
- `backend/src/main/java/com/enrola/conversation/domain/`
  - `Lead`, `Consent`, `Conversation`, `Message`, `BookingIntent`,
    `EvaluationSnapshot`;
  - closed enums/value objects for legal status, direction, delivery, booking,
    and next action.
- `backend/src/main/java/com/enrola/conversation/application/`
  - `LeadConversationService`;
  - `ConversationRepository`, `ConversationModelGateway`,
    `OutboundMessagePort`, `ConversationEvaluator`, `Clock`, and ID ports.
- `backend/src/main/java/com/enrola/conversation/adapter/in/http/`
  - command/query controllers, DTO records, validation, exception mapping.
- `backend/src/main/java/com/enrola/conversation/adapter/out/persistence/`
  - explicit `JdbcClient` repositories and row mappers.
- `backend/src/main/resources/db/migration/`
  - Flyway schema for leads, conversations, messages, booking intents,
    evaluation snapshots, and evaluation signals.
- A deterministic `local-demo` fixture adapter for the approved Maya scenario,
  isolated by profile and visibly named as a fixture.
- Domain, application, persistence, contract, and HTTP tests.
- `src/lib/conversationGateway.ts` and generated or hand-checked TypeScript
  response types derived from the reviewed OpenAPI contract.
- Backend run and architecture documentation.

### Modify in Build

- `src/App.tsx`: replace local scenario/session ownership with
  `ConversationGateway` results while preserving layout, copy, automatic-send
  language, and the independent quality panel.
- `tests/browser-proof.mjs`: start from a fresh backend fixture, drive the real
  React/Spring loopback boundary, and retain desktop/phone visual proof.
- `package.json`: add bounded local orchestration and contract-check commands;
  do not introduce a production deployment script.
- `README.md`: document the two local processes, contract ownership, proof
  profile, and explicit non-goals.
- `backend/README.md`: replace the Spec-proof warning with the approved Build
  boundary and exact test commands.

### Delete in the same Build transition

- `src/data/scenario.ts` from executable frontend source. The canonical Maya
  fixture moves to the backend `local-demo` adapter and shared contract tests.
- `src/lib/session.ts`. The browser no longer owns import/send/reply legality.
- `src/lib/session.test.ts`. Replace it with gateway/view-state tests and
  backend domain transition tests.
- The `proof` default profile and
  `adapter/out/fixture/ProofFixtureConfiguration.java` in its Spec-proof form.
  Replace it with the intentionally named `local-demo` fixture profile; do not
  retain two fixture routes.
- Proof-only `/api/v1/proof/**` controller routes from any non-local runtime.
  The local demo driver remains profile-bound and cannot be discovered when
  the profile is inactive.

The approved root `SPEC.md`, root `spec.html`, and
`evidence/approved-static-proof/` remain as historical design evidence. They
are not runtime paths and are not deleted.

### Residue checks for Build

```sh
git ls-files --error-unmatch src/data/scenario.ts src/lib/session.ts src/lib/session.test.ts
# Expected: non-zero; no listed path remains tracked.

rg -n 'from "\\./data/scenario"|from "\\./lib/session"|initialSession|completedStages|isWaitingForReply' src
# Expected: no matches.

rg -n -i 'awaiting.?approval|approve.?and.?send|send.?confirmation|human.?approval' src backend/src
# Expected: no executable-path matches.

rg -n -i 'chatgptAuthTokens|accessToken|refreshToken|api\\.openai\\.com|backend-api' backend/src
# Expected: no matches.

rg -n '/api/v1/proof|ProofFixtureConfiguration|spring\\.profiles\\.default=proof' backend/src backend/README.md README.md
# Expected: no non-local or stale proof path after the Build transition.

git diff --check
```

## Frontend/backend contract

The proposed OpenAPI source is
`backend-spec/contract/conversation-api.yaml`. The observed import response is
`backend-spec/contract/conversation-view.example.json`.

### Ownership map

| Current React shape | Backend contract | Target owner |
| --- | --- | --- |
| `lead` fixture | `ConversationView.lead` | Java persists and returns; React renders |
| `SessionState.imported` | conversation existence + lead view | Java |
| `completedStages` / `isWaitingForReply` | `status` + `nextAction` | Java |
| `messages[]` in component state | `ConversationView.messages[]` | Java persists; React projects |
| `Sent automatically` literal | outbound `sendMode: AUTOMATIC`, `deliveryStatus: SENT` | Java fact; React copy |
| `currentStage().score/signals` | `latestEvaluation` plus ordered `evaluations[]` | independent evaluator writes; React renders |
| final “short course chat” text | `bookingIntent.status: ACCEPTED`, `nextAction: COURSE_CHAT_ACCEPTED` | Java transition |
| active consent / STOP row | `consent.status`, `active`, `optedOutAt` | Java hard fact |

### Commands and query

1. **Import and start**
   `POST /api/v1/leads/imports`.
   The request contains the mocked lead facts and active consent. Java creates
   the lead/conversation and immediately processes the first eligible outbound.
   A `201` response is already `AWAITING_REPLY` and contains the sent opening
   plus its independent evaluation when available.
2. **Read**
   `GET /api/v1/conversations/{conversationId}` returns the complete React
   projection. React does not reconstruct domain state from message counts.
3. **Inject deterministic reply**
   only the `local-demo` profile exposes a fixture driver equivalent to the
   proof route. The frontend’s progression control advances the fixture’s
   external inbound event; it does not approve or command an outbound. Java
   decides whether another outbound is legal and sends it automatically.

The integration changes the first pacing detail: importing Maya returns the
first sent outbound in the same response. This is the cleanest way to honour
automatic sending. The approved visual language remains, but React must not
retain a browser-only pre-send domain state once Java is the owner.

### Response invariants

- `OUTBOUND + SENT` always has `sendMode: AUTOMATIC`.
- `INBOUND + RECEIVED` has no `sendMode`.
- `OPTED_OUT` implies `consent.active=false`, `nextAction=DO_NOT_SEND`, and no
  later outbound.
- `BOOKING_COMPLETE` implies `bookingIntent.status=ACCEPTED`.
- Each evaluation links to one sent outbound message and names `source` and
  `evaluatorVersion`.
- Missing or failed evaluation never changes message delivery or conversation
  status.
- React treats the response as authoritative and owns only loading, focus,
  optimistic display restraint, and recoverable request errors.

### HTTP failure shape

- `400`: invalid request shape or missing required lead/reply text.
- `404`: conversation does not exist.
- `409`: event is illegal for the current state or optimistic version.
- `503`: a required generation/send dependency is unavailable before a send is
  recorded.

No endpoint exposes a pending-approval resource or approve/send command.

## Chosen architecture

### Overall shape

One Spring Boot modular monolith:

```text
React ConversationGateway
        |
        v
Spring MVC command/query DTOs
        |
        v
LeadConversationService  (@Transactional at durable boundaries)
        |
        +--> Conversation aggregate (legal state and send eligibility)
        +--> ConversationRepository port
        +--> ConversationModelGateway port
        +--> OutboundMessagePort
        `--> ConversationEvaluator port (separate result path)
```

The package is organised by the conversation feature, then by
domain/application/adapter responsibility. There is no “services/util/common”
layer and no framework annotation in the domain.

### Domain model

**Lead**

- stable internal ID and external CRM ID;
- name, course, situation, and study preference;
- no CRM client or provider payload leaks into the aggregate.

**Consent**

- `ACTIVE` or `OPTED_OUT`;
- `optedOutAt` when terminal;
- exact bounded rule: trimmed, case-insensitive reply equal to `STOP`;
- no policy score, jurisdiction, or compliance workflow.

**Conversation**

- lead ID, status, optimistic version, created/updated timestamps;
- legal statuses: `READY_TO_SEND`, `AWAITING_REPLY`,
  `BOOKING_COMPLETE`, `OPTED_OUT`;
- append-only ordered messages;
- booking intent: `NOT_OFFERED`, `OFFERED`, `ACCEPTED`;
- list of independent evaluation snapshot IDs.

**Message**

- inbound/outbound direction, immutable body, occurred time;
- inbound is `RECEIVED`;
- outbound becomes `SENT` only with a sender receipt and
  `sendMode=AUTOMATIC`.

**EvaluationSnapshot**

- sent outbound message ID;
- evaluator source and version;
- overall score, six ordered signals, summary, explanation, assessed time;
- immutable and append-only. Re-evaluation creates a new snapshot rather than
  rewriting history.

### Legal transition table

| Current state | Input | Java action | Result |
| --- | --- | --- | --- |
| new | active lead imported | persist lead/conversation; request structured opening; verify eligibility; auto-send | `AWAITING_REPLY` |
| `AWAITING_REPLY` | exact STOP | append inbound; set consent opted out; bypass model and sender | `OPTED_OUT` |
| `AWAITING_REPLY` | ordinary reply | append inbound; ask model gateway for structured proposal | `READY_TO_SEND` until Java applies proposal |
| `READY_TO_SEND` | valid continue proposal | validate consent/state; auto-send draft | `AWAITING_REPLY` |
| `READY_TO_SEND` | valid offer-booking proposal | auto-send; mark booking offered | `AWAITING_REPLY` + `OFFERED` |
| `READY_TO_SEND` | accept-booking proposal after offer | mark intent accepted; no further outbound required | `BOOKING_COMPLETE` |
| terminal state | any send/reply attempt | reject; persist nothing | unchanged |

The model’s proposal is data:

```text
interpretation: one closed intent value
suggestedPurpose: CONTINUE_CONVERSATION | OFFER_BOOKING | COMPLETE_BOOKING
draft: required only for an outbound purpose
```

Java checks whether that purpose is legal in the current aggregate. A model
cannot opt a lead back in, skip the booking offer, send from a terminal state,
write a sent receipt, or create an evaluation snapshot.

### Application services and transaction boundaries

`LeadConversationService` is the single orchestration entry:

- load or create the aggregate;
- apply inbound hard facts first;
- request a model proposal only when still active;
- ask the aggregate to validate the proposed transition;
- cross the sender port automatically when eligible;
- persist authoritative state;
- publish a sent-message fact for separate evaluation.

Build uses `@Transactional` on public concrete service methods and an
optimistic conversation version. The domain remains plain Java. There is no
remote call inside a fictionally “atomic” database transaction.

For the deterministic Build, sender and model adapters are in-process and the
state transition can commit in one transaction. A future real SMS provider
would create an unavoidable database/network dual-write boundary; an outbox or
provider idempotency strategy must be designed when that provider is chosen,
not pre-installed now.

### Persistence

Proposed local/durable store: PostgreSQL with Flyway and explicit
`JdbcClient` repositories.

Tables:

- `lead`
- `conversation` with optimistic `version`
- `message`
- `booking_intent`
- `evaluation_snapshot`
- `evaluation_signal`

This is chosen over JPA because the important behavior is append and legal
transition, not object-graph navigation. Explicit SQL keeps persistence mapping
visible, avoids lazy-loading behavior in the domain, and makes ordered messages
and immutable evaluations obvious. It is chosen over Spring Data JDBC’s
whole-aggregate save for this shape because message/evaluation child
collections grow by append.

Pure domain tests remain database-free. Repository integration tests use a
temporary PostgreSQL container and Flyway from a clean database. The Spec proof
does not implement or claim this persistence.

### HTTP adapter

Spring MVC is enough. The flow is imperative and each command returns one
bounded projection; WebFlux would add a second programming model without a
latency or concurrency fact that demands it.

Java records define request/response DTOs. DTOs never expose persistence
entities, model protocol objects, prompts, provider receipts, or credentials.
OpenAPI is checked against the controller and used to derive client types.

### Model gateway and official Codex App Server boundary

Initial Build: `DeterministicConversationModelGateway` only. It owns the exact
Maya fixture and returns structured proposals. No OpenAI call is made.

Future, separately authorised adapter:

```text
ConversationModelGateway
  -> CodexAppServerModelGateway
      -> local `codex app-server` child process over stdio JSONL
          -> managed ChatGPT device-code auth owned by Codex
```

Rules:

- perform the documented `initialize` / `initialized` handshake;
- generate and version the JSON schema from the installed app-server version;
- use one thread for conversation generation and a strict turn
  `outputSchema` for `interpretation`, `suggestedPurpose`, and `draft`;
- use `account/login/start` with `type: chatgptDeviceCode` only when local
  managed login is needed;
- app-server owns token persistence and refresh;
- Java never requests, accepts, stores, logs, or serialises external ChatGPT
  tokens;
- never use experimental `chatgptAuthTokens`, a private ChatGPT endpoint, or
  the experimental WebSocket transport;
- the React browser never connects to app-server.

App-server events and model text are untrusted input. The adapter validates the
closed output schema and maps it to a proposal; only the aggregate can turn it
into state.

### Independent evaluator boundary

`ConversationEvaluator` is not a method on the model gateway and not a field in
the generation proposal.

It receives:

- the persisted conversation transcript up to the sent outbound;
- the lead/course facts that ground that turn;
- the immutable sent outbound message.

It does not receive:

- generator hidden reasoning;
- a generator-proposed score;
- a transition decision;
- authority to edit the message, consent, booking, or conversation state.

It returns a versioned evaluation result. The application persists that result
as a separate snapshot linked to the sent outbound. The UI labels the source
from this envelope.

A future model-backed evaluator may use the same official local App Server
transport, but uses a separate adapter configuration, thread, output schema,
prompt/version, and persistence path. Prefer a different evaluator model when
available, but model identity alone does not establish validity. Independence
means a separately invoked, separately versioned judgment with no generator
authority. Validity comes from calibration against stable human-reviewed
examples.

Evaluation failure does not roll back or misreport a sent message. The query
returns the sent conversation and either the last valid snapshot or an explicit
quality-unavailable state. This behavior is proposed; the Spec proof proves
separate representation, not failure isolation.

### Test seams

- construct `Conversation` directly for exhaustive transition tests;
- inject `Clock`, IDs, repository, model gateway, sender, and evaluator;
- use deterministic fixtures for exact transcript and quality regression;
- test controller/JSON with a full Spring context and no service;
- test SQL adapter separately from domain logic;
- drive the approved React surface against the real loopback Spring process
  for the Test Gate.

## End-to-end flow

### Import and first automatic send

1. The client submits the mocked Maya lead with active consent.
2. Java creates `Lead`, `Conversation`, and `BookingIntent.NOT_OFFERED`.
3. The deterministic/model gateway suggests an opening draft.
4. The aggregate validates active consent and `READY_TO_SEND`.
5. The application crosses `OutboundMessagePort` automatically. No approval
   resource or human gate exists.
6. Java records the sent outbound and returns `AWAITING_REPLY`.
7. The separate evaluator creates snapshot 84; the client renders it when
   available.

### Ordinary reply and next action

1. The inbound adapter appends Maya’s reply.
2. Java checks exact STOP first.
3. For an ordinary reply, the model gateway suggests a structured
   interpretation, purpose, and draft.
4. Java validates the purpose, sends automatically, persists, and schedules
   independent evaluation.
5. The response/query projection produces scores 89 then 93 for the approved
   deterministic scenario.

### Opt-out

1. Any received text equal to STOP after trimming and case-folding is appended.
2. Java moves consent and conversation to `OPTED_OUT` before calling the model.
3. No draft or send is possible from the terminal state.
4. The client quietly shows opt-out and `DO_NOT_SEND`; no policy dashboard is
   added.

### Booking completion

1. The third outbound offers a short course chat and marks the booking intent
   `OFFERED`.
2. Maya’s acceptance is appended as inbound.
3. The model may suggest `COMPLETE_BOOKING`.
4. Java permits it only because an offer exists and the conversation is active.
5. Booking intent becomes `ACCEPTED`, conversation becomes
   `BOOKING_COMPLETE`, and the client shows the existing clear next step.

“Complete” here means the lead accepted the course-chat handoff. It does not
claim a calendar time was scheduled; calendar integration is out of scope.

## Alternatives and interview tradeoffs

### Chosen: Java 21 + Spring Boot 4.1 modular monolith

Why it fits this interview:

- closed enums, records, and aggregate methods make legal state transitions
  easy to read and hard to bypass accidentally;
- ports make deterministic fixtures, a future App Server client, evaluator,
  sender, and persistence independently testable;
- Spring MVC, dependency injection, JDBC, transactions, validation, and test
  support remove plumbing without hiding the domain;
- the small proof shows Java’s value at the exact risk boundary instead of
  showcasing framework breadth.

Costs stated honestly:

- a second language/toolchain adds DTO and contract synchronisation work;
- Java edit/compile cycles are slower than the current Vite loop;
- the Codex App Server publishes TypeScript/JSON schemas, not a first-party
  Java client, so the future Java JSON-RPC adapter is custom boundary code;
- careless Spring layering could create ceremony. The architecture counters
  that with one feature, one aggregate, one application service, and explicit
  adapters.

### Credible alternative: TypeScript/Node backend

TypeScript would be the fastest iteration path:

- share contract types and fixtures with React;
- one package manager, test runner, and JSON-first model ecosystem;
- simpler app-server protocol consumption.

It is not rejected as incapable. With discriminated unions, runtime schema
validation, a real repository boundary, and disciplined state-machine code it
could implement this flow well.

Java is chosen because this exercise is specifically testing whether Java is a
clean foundation. The bounded state machine, transaction boundary, and
independent ports give Java a material job. The proof shows that the result
stays understandable rather than becoming a generic Spring stack.

### Rejected: Spring AI or direct OpenAI HTTP client now

This would collapse the required authentication boundary, tempt API-key or
token handling, and add a real provider call outside scope. The future model
adapter must use the official local Codex App Server only.

### Rejected: WebFlux/reactive pipeline

There is no observed concurrency or streaming requirement that benefits the
user decision. Reactive state and transaction semantics would make a
three-turn imperative workflow harder to explain.

### Rejected: workflow engine, broker, or microservices

The flow has one aggregate and four meaningful states. A workflow engine or
distributed topology would add operational state, retries, and reconciliation
before any external boundary justifies them.

### Rejected: JPA aggregate graph

JPA is familiar and could work, but the demo needs explicit appends and legal
transitions more than navigation or change tracking. `JdbcClient` keeps SQL and
transaction boundaries visible in an interview and keeps the domain free of
ORM behavior.

## Evaluation strategy

### Deterministic regression suite

Keep scenarios as data owned by the backend test/local-demo boundary:

1. **Approved Maya happy path**
   import → automatic opening → two useful reply/response pairs → course-chat
   offer → acceptance. Assert exact message order, state sequence, automatic
   send, scores `84/89/93`, six signal names, booking acceptance, and response
   contract.
2. **Immediate STOP**
   run after each outbound position. Assert terminal consent, no model/sender
   call after STOP, no later outbound, and stable prior evaluations.
3. **Illegal events**
   reply before a send, duplicate terminal reply, booking completion without an
   offer, evaluation for an unsent message. Assert rejection and unchanged
   durable state.
4. **Malformed model proposal**
   missing draft, unknown purpose, or complete-booking before an offer. Assert
   no send and a recoverable application error.
5. **Independent evaluator failure**
   sender succeeds while evaluator fails. Assert the sent message and
   conversation remain authoritative and quality is explicitly unavailable.
6. **Persistence/concurrency**
   restart recovery, ordered appends, optimistic version conflict, migration
   from a clean PostgreSQL database.

Every test fixes clock and IDs. Snapshot tests are used only for stable API
examples, not as a substitute for domain assertions.

### Per-turn quality evaluation

For each sent outbound, the evaluator produces:

- overall `0–100`;
- Context use, Relevance, Empathy & tone, Grounding, Clarity, and Next step;
- one thread summary;
- one plain-language explanation;
- source, evaluator version, and timestamp.

The evaluator judges the sent artifact after the send decision. It cannot
rewrite the draft or decide the next state.

### Ongoing evaluation

- Maintain a small versioned corpus of deterministic transcripts: the approved
  Maya scenario plus focused variations for ambiguity, pacing, grounding,
  opt-out, and booking.
- Add stable human-reviewed expected bands and rationale for a subset. These are
  calibration references, not a claim of objective truth.
- Run generator candidates against the same corpus, then evaluate every
  resulting turn with the independently versioned evaluator.
- Compare by scenario, criterion, and evaluator version. Never compare scores
  across evaluator versions without re-running the baseline.
- Review disagreements and regressions as examples, not just an average score.
- Keep evaluator output advisory. A low score cannot block consent/opt-out
  handling, undo a sent message, or mutate booking.

The Spec proves the envelope and deterministic UI shape. It does not prove that
84, 89, or 93 are valid measurements.

## Spec proof of concept

### Coordinates

- Root:
  `/Users/isaac/Documents/Codex/2026-07-28/enrola-java-prototype/backend`
- Proof revision:
  `d153c1c0e949eb315de4b8b942acb06c92a7b9ce`
- Evidence:
  `backend-spec/evidence/proof-run.md`
- Contract:
  `backend-spec/contract/conversation-api.yaml`
- Observed response:
  `backend-spec/contract/conversation-view.example.json`

### Real slice built

- pure Java aggregate and value records;
- model, evaluator, sender, clock, and repository ports;
- deterministic in-process fixture adapters behind `proof`;
- one Spring MVC controller and exception mapper;
- four full-context HTTP scenarios;
- live loopback HTTP run with inspected JSON bodies.

### Observed result

- Spring Boot 4.1 started on Java 21.
- Four tests passed with no failure.
- Import returned Maya’s first outbound as `SENT + AUTOMATIC` with independent
  evaluator source/version and score 84.
- Three replies returned `BOOKING_COMPLETE`, booking `ACCEPTED`, six messages,
  three evaluations, and score 93.
- STOP returned `OPTED_OUT`, two messages, and no later outbound.
- An illegal reply after completion returned conflict.
- The server shut down gracefully; no process or container remained.

### Learning and design re-derivation

The first compile showed that Spring Boot 4.1 modularises MVC test support into
`spring-boot-starter-webmvc-test`. The proof now declares that dependency
explicitly. The architecture keeps test dependencies precise rather than
falling back to an older Spring package or version.

The proof also makes the persistence limit sharp: a port and aggregate are not
evidence of durability. The target design therefore names concrete SQL tables,
optimistic versioning, migrations, and restart tests while keeping those claims
PROPOSED.

### Limitations

The proof uses an in-memory mutable repository and fixed clock. It has no real
transaction, database, restart, model, evaluator validity, provider, failure
injection, auth, security, or deployment. The browser-control surface blocked
loopback JSON, so the live API was observed through parsed direct-HTTP bodies,
not a browser. No React integration was attempted.

These limits do not prevent the Spec decision: the proof exists to show whether
the Java/Spring structure can express the critical ownership boundaries
cleanly. They do prevent any production or integration claim.

## Ordered implementation and documentation plan

Build starts only after explicit Human Spec Gate approval.

1. **Freeze contract and state machine**
   - approve OpenAPI names, exact state vocabulary, and first-import automatic
     send semantics;
   - add contract validation in Java and TypeScript.
2. **Complete durable domain**
   - split the proof’s compact aggregate into reviewed value types without
     changing transitions;
   - add exhaustive pure Java transition tests.
3. **Add persistence**
   - Flyway migrations and PostgreSQL `JdbcClient` adapter;
   - public transactional application methods and optimistic version checks;
   - repository integration and restart tests.
4. **Establish deterministic local-demo adapters**
   - move the approved Maya scenario to the backend fixture boundary;
   - keep generator, sender, clock, and evaluator deterministic;
   - delete the Spec `proof` default profile and proof-only route shape.
5. **Complete HTTP adapter**
   - generic lead import, conversation query, profile-bound inbound fixture
     driver, DTO validation, and error contract.
6. **Transition React**
   - add `ConversationGateway`;
   - replace browser domain state with server projection;
   - preserve the approved visual language and quality presentation;
   - delete scenario/session runtime ownership in the same change.
7. **Prove the real local experience**
   - run Java and React from a fresh checkout;
   - drive desktop and phone flows plus STOP and independent-evaluator failure;
   - reconcile browser evidence with domain/HTTP/persistence checks.
8. **Document together**
   - root run instructions, backend architecture, contract ownership,
     deterministic profile, credential boundary, test limits, and explicit
     future App Server seam.

Not in this Build: `CodexAppServerModelGateway`, real ChatGPT login, real model
calls, CRM/SMS adapters, calendar booking, auth, deployment, or production
release.

## Outcome-focused proving recipes for Test

### Recipe 1 — real interviewer journey

**Outcome:** the approved experience is backed by Java-owned state without
introducing approval or self-grading.
**Actor:** interviewer or product developer.
**Nearest real interface:** the existing React app over loopback HTTP to the
real Spring process.
**Setup:** fresh checkout; local PostgreSQL fixture; `local-demo` profile; no
credentials or external services.

Actions:

1. Open the React app at desktop width.
2. Import Maya.
3. Observe the first outbound already marked sent automatically.
4. Advance each deterministic inbound event.
5. Observe messages, scores 84/89/93, six signal explanations, booking offer,
   and accepted course-chat outcome.
6. Refresh the browser and restart Spring; observe the durable conversation
   return unchanged.
7. Repeat the visible flow at phone width and keyboard navigation.

Failure changes:

- lost visual tone, incorrect order, approval implication, or self-grading
  implication returns exact browser evidence to Build;
- a contract or ownership mismatch returns to Spec;
- a passing journey proceeds to Isaac’s Test Gate with deterministic limits.

Cleanup: stop local processes and remove only the task-owned database
container/volume.

### Recipe 2 — immediate opt-out through the real interface

**Outcome:** STOP is terminal and quiet.
**Actor:** same local user.
**Interface:** React plus Spring local-demo reply driver.

Actions:

1. Import Maya and observe the automatic opening.
2. Inject STOP at each supported conversation position.
3. Observe the quiet opt-out fact, no further outbound, and no approval or
   compliance dashboard.
4. Refresh/restart and observe the terminal state persist.

A later outbound or recoverable “continue” control is immediate Build rework.

### Recipe 3 — evaluation independence

**Outcome:** generation and delivery remain true when evaluation is
unavailable.
**Actor:** local developer.
**Interface:** React plus a maintained evaluator-failure fixture.

Actions:

1. Configure only the evaluator fixture to fail.
2. Import/advance one turn.
3. Observe the outbound as sent automatically and the thread intact.
4. Observe quality as unavailable or retaining the last valid snapshot; it must
   not display a fabricated score.
5. Restore the evaluator fixture and observe a new versioned snapshot without
   rewriting the sent message.

If evaluator failure blocks or reverses delivery, return to Build. If the UI
cannot describe this without implying generator self-grade, return to Spec.

### Supporting automation

- pure domain transition matrix;
- HTTP/OpenAPI contract tests;
- repository/migration/restart tests on PostgreSQL;
- deterministic transcript/evaluation regressions;
- frontend type/build/component tests;
- residue scans and `git diff --check`.

Automation establishes structure. The browser journey establishes whether the
approved product still feels right.

## Spec Review

**Verdict:** `ready for human Spec Gate`.

The independent focused review examined the governing brief, approved frontend
Spec and implementation, backend Spec, contracts, proof source, and proof
record at immutable Spec revision
`bcf4de3b99ede595fafafd47d59f7dd143125cb6`. It independently reproduced the
four deterministic Spring scenarios from proof revision
`d153c1c0e949eb315de4b8b942acb06c92a7b9ce`.

It found no material intent, architecture, proof, or clean-transition gap. In
particular, the reviewed design keeps state and sending authority in Java,
makes STOP terminal, sends eligible outbound messages without approval, bounds
booking completion to the accepted course-chat handoff, and separates the
generator and evaluator by invocation, configuration, version, persistence,
and authority.

The review retained these honest limitations:

- PostgreSQL persistence, restart behavior, transaction boundaries,
  evaluator-failure behavior, React integration, real generation, real
  evaluation validity, and external delivery remain proposed rather than
  proved.
- The proof is a deterministic architectural slice, not the backend Build.
- Import-triggered first send intentionally replaces the approved client's
  current two-click import-then-start pacing with a one-step autonomous start.
  The review considers this the cleaner expression of the brief, but Isaac
  should knowingly accept that experience change at the gate.

The exact gate decision is whether to approve this Java/Spring foundation and
its one-step import-triggered automatic first send for Build, or return the
Spec for rework. The full review record is
`backend-spec/evidence/spec-review.md`.
