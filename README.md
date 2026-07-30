# Enrola

Enrola is a local conversation demo built with React, Java, Spring Boot, and
PostgreSQL. In the default deterministic mode, import one fictional course
lead, watch four automatic outbounds carry a seven-message conversation through
confirmation, and see a separate post-send quality assessment update beside it.

The idea behind the system is deliberately strict:

> **Java owns the conversation's facts and legal transitions. The model may
> propose, never decide. Quality is observed after send and can never alter
> what was sent.**

That rule is visible in the code. Consent, opt-out, send eligibility, booking
progress, message-text eligibility, messages, and evaluation linkage live in
the Java domain. Before any automatic send, the aggregate rejects unsupported
constrained facts, missing exact opt-out wording, and unresolved placeholders.
The React client renders the backend's projection and owns only browser
concerns such as loading, focus, errors, and the conversation identifier in the
URL.

## Architecture at a glance

```text
React + Vite :4175
        |
        | /api (development proxy)
        v
Spring MVC :4186
        |
        v
LeadConversationService
        |
        +-- Conversation aggregate -------- facts + transitions + pre-send rules
        +-- ConversationRepository port --- PostgreSQL adapter
        +-- ConversationModelGateway ------ local default or Codex opt-in
        +-- ConversationEvaluator --------- fixture default or real post-send adapter
        `-- OutboundMessagePort ------------ deterministic local adapter
```

“Ports and adapters” simply means the core application depends on small
interfaces, while database, model, evaluator, and delivery details plug in at
the edges. The domain stays in charge whichever adapters are used.

The fuller design is in [docs/architecture.md](docs/architecture.md). The
reviewed frontend and backend design records, contracts, and proof records live
under [`docs/`](docs/).

## Run it in your browser

[![Open in GitHub Codespaces](https://github.com/codespaces/badge.svg)](https://codespaces.new/isaacasamoah/enrola-java-prototype?quickstart=1)

This opens the repository in a hosted development container with Node.js and
Docker-in-Docker. It does not start Enrola automatically: it is the same
three-process demo, using the quickstart commands below unchanged. Skip the
clone step because the codespace opens at the repository root, then continue
from `docker network create enrola-demo`.

When you reach terminal 3, run this Codespaces-only command in that same
terminal before starting React. It allows Vite to accept this codespace's exact
forwarded frontend host:

```sh
export __VITE_ADDITIONAL_SERVER_ALLOWED_HOSTS="${CODESPACE_NAME}-4175.${GITHUB_CODESPACES_PORT_FORWARDING_DOMAIN}"
```

Then run the existing terminal 3 block unchanged. The first boot takes longer
while Docker pulls the PostgreSQL and Maven images. When Vite is ready, open
**Enrola frontend** from the codespace's **Ports** tab; GitHub serves the
forwarded port at an authenticated HTTPS URL.

## Codex App Server demo mode

**Your ChatGPT account, your machine, your quota.** Setting
`ENROLA_GENERATION_PROVIDER=codex` opts this local demo into real message
generation and post-send evaluation through the official
`codex app-server --stdio` protocol and managed ChatGPT sign-in. The default remains
`ENROLA_GENERATION_PROVIDER=local`, which is deterministic, credential-free,
and needs no account.

In Codex mode, the demo viewer plays Maya instead of advancing scripted fixture
replies. The reply composer accepts up to 480 characters and includes three
editable quick-reply prefills. Sending records and renders Maya’s exact text
first, then shows Enrola composing while the model prepares its response and
the post-send assessment. Typed `STOP` uses the same case-insensitive opt-out
transition and immediately hides the composer. If generation is unavailable,
Maya’s reply remains visible and durable; refreshing restores a bounded retry
for Enrola’s response. The deterministic mode keeps its scripted reply control
and fixture journey unchanged.

Codex mode is deliberately demo-scoped: one user, on their own machine, using
their own account. The official App Server owns and refreshes its credential;
Enrola has no API-key, bearer-token, external-token, or credential-storage
path. Enrola displays only the documented approval URL, one-time code, and
bounded availability state.

The accepted limit is equally important: `codex-cli 0.145.0` did not prove
structural read isolation for the agent turn. The original engineering
rejection and Isaac's explicit demo-scope override are both preserved in the
[managed ChatGPT decision record](docs/spec/codex-signin.md). That caveat must
be lifted before this becomes a multi-user, deployed, or production claim.

### Conversation design ownership

Codex-mode instructions have two owners. Engineering keeps the safety contract
in Java: application JSON remains quoted untrusted data, the aggregate computes
the exact legal-purpose set, every selected purpose must belong to it, factual
grounding and completion requirements stay bounded, and the exact opt-out
ending, 480-character limit, and one-question maximum still govern. The
conversation designer owns pacing, the choice among legal purposes, generation
style, and the assessment rubric in
[`backend/src/main/resources/conversation-design/default.md`](backend/src/main/resources/conversation-design/default.md).
That single versioned document supplies an optional shared `## Voice` section plus required
`## CONTINUE_CONVERSATION`, `## OFFER_BOOKING`, `## COMPLETE_BOOKING`, and
`## CLOSE_CONVERSATION` sections for generation and a required
`## Assessment rubric` for the judge. Only the currently legal purpose sections
are composed after the generation safety contract; the rubric is composed into
the separate post-send judge task.

The aggregate always permits continued conversation while active. After at
least one lead reply it may also permit a first booking offer, and after an
offer it may permit completion. Those are possibilities, not a turn-count
schedule: Codex reads the actual conversation and chooses which legal purpose
fits. The aggregate caps automatic outbounds at 12 and reserves the twelfth for
one graceful terminal close, so Codex mode cannot wander unbounded.

The design document is trusted prose, not customer input. It changes only
through a reviewed repository change; there is no runtime upload path. A local
designer may point `ENROLA_CONVERSATION_DESIGN` at an absolute Markdown file
for iteration, but Codex-mode boot fails with a named error if the document is
missing a required section, repeats or invents a section, or leaves one empty.
The first line may be `version: <slug>`; otherwise Enrola records a SHA-256
content version. Every Codex proposal persists and projects that
`designVersion`, including a proposal Java refuses before send.

The deterministic local generator never reads this document and projects
`designVersion: null`. Its fixture wording therefore does not change when a
designer edits the file. The one current fixture change is separate and
intentional: the accepted course chat now carries the authoritative
`https://meet.example.invalid/diploma-community-services-chat` meeting link
instead of an enrolment link.

The Anna reference and v2 annotations are preserved in the
[conversation-design evidence](docs/evidence/conversation-design/anna-reference.md).
The legal-set rules, live transcripts, judge scores, deterministic byte
contract, and end-stop evidence are in the
[purpose-freedom v2 proof](docs/evidence/conversation-design/purpose-freedom-v2-proof.md).
The earlier v1 default-versus-variant proof remains in
[the v1 proof record](docs/evidence/conversation-design/proof-run.md).

With Java 21, Maven, and `codex-cli 0.145.0` available on the host, use a fresh
empty working directory and start the documented managed login from `backend/`:

```sh
export ENROLA_CODEX_WORKING_DIRECTORY="$(mktemp -d)"
mvn --batch-mode \
  org.codehaus.mojo:exec-maven-plugin:3.6.2:java \
  -Dexec.mainClass=com.enrola.conversation.adapter.out.codex.CodexDeviceCodeLogin
```

The helper first reports whether a managed ChatGPT sign-in already exists. It
prints a device URL and code only when sign-in is unavailable. After sign-in is
available, start Spring on the host so it can own that local App Server process:

```sh
ENROLA_GENERATION_PROVIDER=codex \
  mvn --batch-mode spring-boot:run \
  -Dspring-boot.run.profiles=local-demo
```

The quickstart PostgreSQL command below exposes only `127.0.0.1:55432`, which
matches the host backend default. The same React journey now uses real
proposals and real post-send assessments, while every draft still passes
through the aggregate's ordinary pre-send hard rules. Generation
unavailability returns the existing generic dependency error. Judge
unavailability keeps deterministic findings as `PARTIAL` and creates no score.
A deterministic evaluation failure creates no snapshot and projects
`UNAVAILABLE`. Neither path silently selects the local fixture. Stop Spring
before removing the empty directory with
`rmdir "$ENROLA_CODEX_WORKING_DIRECTORY"`.

### Post-send assessment

The account-free default keeps the exact canned `84 → 89 → 93 → 92` fixture
scores and labels them **Fixture quality example**. It does not claim to inspect
message text and does not run real guardrails.

Codex mode replaces that fixture with two separate visible axes:

- deterministic guardrails inspect the exact sent artifact for unsupported
  concrete values, exact opt-out wording, SMS shape, template residue, and
  competing next steps; and
- a fresh judge task scores context use, relevance, empathy and tone,
  grounding, clarity, and next step from 0 to 100. The displayed score is the
  rounded mean of those six values.

A deterministic `FAIL` is never averaged into the judge score. The panel may
therefore show a coherent result such as `FAIL + 56`. The judge uses the same
model, managed account, quota, and App Server transport as generation, but a
fresh thread and separate prompt. The product claims only task and structural
independence: **Same model · separate judge prompt · post-send only**. The
evaluator has no path to veto, retry, regenerate, authorize, or roll back a
send.

Every real snapshot records guardrail, design, rubric, prompt, model, and effort
versions. The approved design and its material limits are in
[`docs/spec/evaluator.md`](docs/spec/evaluator.md); the implementation proof is
in [`docs/evidence/evaluator/build-proof.md`](docs/evidence/evaluator/build-proof.md).

## Five-minute quickstart

You need Docker and either Node.js 20.19–20.x or Node.js 22.12 and newer. The
commands below run Java, Maven, and PostgreSQL in containers, so no local Java
installation is required.

Clone the repository:

```sh
git clone https://github.com/isaacasamoah/enrola-java-prototype.git enrola
cd enrola
docker network create enrola-demo
```

In terminal 1, start PostgreSQL and wait until it reports that it is ready:

```sh
docker run --rm \
  --name enrola-postgres \
  --network enrola-demo \
  -p 127.0.0.1:55432:5432 \
  -e POSTGRES_HOST_AUTH_METHOD=trust \
  -e POSTGRES_USER=enrola \
  -e POSTGRES_DB=enrola \
  postgres:15-alpine
```

In terminal 2, from the repository root, start Spring Boot:

```sh
docker run --rm \
  --name enrola-backend \
  --network enrola-demo \
  -p 127.0.0.1:4186:4186 \
  -e ENROLA_DATABASE_URL=jdbc:postgresql://enrola-postgres:5432/enrola \
  -e ENROLA_DATABASE_USER=enrola \
  -v enrola-maven-cache:/root/.m2 \
  -v "$PWD/backend":/workspace \
  -w /workspace \
  maven:3.9.11-eclipse-temurin-21 \
  mvn --batch-mode spring-boot:run \
  -Dspring-boot.run.profiles=local-demo \
  -Dspring-boot.run.arguments=--server.address=0.0.0.0
```

In terminal 3, start React:

```sh
cd frontend
npm ci
npm run dev -- --port 4175
```

Open [http://127.0.0.1:4175](http://127.0.0.1:4175) and choose **Import CRM
lead**. Import is intentionally the start action: Java immediately processes
the first eligible proposal and sends only after the aggregate accepts its
text. Each later control injects a deterministic reply at the local provider
boundary; Java decides whether another send is legal. The terminal booking
transition is the final confirmation send, subject to those same hard rules,
not a separate silent state change.

The local-demo route
`POST /api/v1/local-demo/scenarios/maya/refused-price/import` makes the same
boundary inspectable with a deliberately unsafe proposal. The returned
conversation remains `READY_TO_SEND`; its history contains the unsent `$499`
proposal as `REFUSED`, with the exact rule failure and no sender receipt or
evaluation.

The URL gains a `conversation` identifier. Refreshing reads that conversation
from PostgreSQL. If you restart only Spring Boot while PostgreSQL keeps running,
the same URL restores the same conversation.

Stop the three processes with `Ctrl-C`, then remove the demo network:

```sh
docker network rm enrola-demo
```

## Verification

Frontend production build and focused gateway tests:

```sh
cd frontend
npm ci
npm run check
```

Backend tests, including Flyway migrations, HTTP scenarios, evaluator
degradation, process exit, and restart recovery against PostgreSQL:

```sh
docker run --rm \
  -e TESTCONTAINERS_HOST_OVERRIDE=host.docker.internal \
  -v /var/run/docker.sock:/var/run/docker.sock \
  -v enrola-maven-cache:/root/.m2 \
  -v "$PWD/backend":/workspace \
  -w /workspace \
  maven:3.9.11-eclipse-temurin-21 \
  mvn --batch-mode test
```

With the three quickstart processes running, the maintained browser journey can
also exercise desktop and phone layouts:

```sh
cd frontend
npx playwright install chromium
npm run test:browser
```

The old Codex browser script assumed the deterministic four-outbound schedule,
so purpose freedom replaces it with an opt-in meaning-driven App Server harness.
It exercises patient questions, explicit acceptance, a stall followed by later
acceptance, unsupported fit, out-of-record scope, and the graceful end-stop,
and emits every transcript plus post-send judge evidence. It consumes managed
ChatGPT quota and is excluded from the ordinary suite:

```sh
cd backend
ENROLA_RUN_LIVE_PURPOSE_PROOF=true \
  mvn --batch-mode -Dtest=CodexPurposeFreedomLiveProofTest test
```

This harness proves the Java → App Server boundary, not React rendering. The
maintained account-free browser journey above remains the UI proof; a Codex v2
browser run is not claimed by this change.

The process-death probe is separate and destructive to that backend-owned
child. First identify the one direct child by PID, parent PID, and exact
`codex app-server --stdio` command; stop only that verified PID. Then run:

```sh
cd "$(git rev-parse --show-toplevel)/frontend"
npm run test:browser:codex-unavailable
```

The probe requires the Java backend to remain alive and expects a visible
unavailable state, no rendered message, and no conversation locator. Restart
Spring afterward; the adapter intentionally does not respawn or fall back.

The post-send evaluator display states can be exercised without an account.
This browser proof routes synthetic backend projections only into the real
React interface; it does not claim those projections traversed Java:

```sh
cd "$(git rev-parse --show-toplevel)/frontend"
npm run test:browser:evaluator-states
```

The Java suite separately proves the domain, persistence, no-authority, and
process-loss boundaries. The opt-in `CodexEvaluatorLiveProofTest` is excluded
unless `ENROLA_RUN_LIVE_EVALUATOR_PROOF=true`; it consumes managed ChatGPT quota
and exists only for an explicit real-evaluator proof run.

## What this does and does not prove

This repository proves that the intended authority boundaries can be expressed
cleanly in a small Java application and experienced through the real React →
Spring → PostgreSQL path. Its tests cover the legal transition matrix, STOP at
every supported stage, pre-send refusal and generated-text self-whitelisting,
automatic sends, refused completion confirmation, ordered persistence, V1
through V5 migration from an empty database, evaluator-failure isolation,
composite evaluation recovery, process-exit degradation, and completed and
refused-conversation restart recovery.

The opt-in Codex mode also proves patient, acceptance, stall, fit-gap,
scope-limit, and aggregate end-stop journeys through managed ChatGPT sign-in,
versioned conversation design and rubric, and bounded degraded states. The deterministic generator
and explicit evaluator fixture remain the account-free default. Codex proposals
use the same durable refusal machinery as local proposals, while evaluation
attaches only after a successful send.

It does **not** prove:

- structural isolation of the Codex agent turn at `0.145.0`;
- real-model calibration or production operating behavior;
- evaluator validity, calibration, or independence from same-model correlated
  blind spots;
- real SMS, CRM, or calendar delivery;
- user identity, multi-tenancy, or production security;
- deployment, scale, provider retry behavior, or production readiness.

Default quality scores are explicitly labelled fixtures. Codex-mode scores are
real model observations, but their validity and calibration are not claimed.
Both paths prove the lack of workflow authority. The official App Server owns
managed ChatGPT credentials outside Enrola; the bounded demo accepts the
unproved structural-isolation caveat without weakening the no-token-handling
conduct rules.

## Repository map

```text
.
├── README.md
├── LICENSE
├── frontend/          React, TypeScript, Vite, and browser proof
├── backend/           Java 21, Spring Boot, Flyway, and PostgreSQL
└── docs/
    ├── architecture.md
    ├── spec/          frontend and backend design records + HTTP contract
    └── evidence/      review and verification records
```

This is a focused demonstration repository. The MIT licence permits reuse; a
formal contribution process is intentionally out of scope.
