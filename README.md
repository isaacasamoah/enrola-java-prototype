# Enrola conversation demo

A local, deterministic React and Spring Boot demo that follows one mocked CRM
lead through an autonomous conversation while an independently represented
quality read changes beside it.

Java owns the lead, consent, opt-out, conversation state, messages, booking
intent, legal transitions, and evaluation snapshots. React renders the backend
projection and owns only request state, focus, errors, and the conversation
locator in the URL.

## Run the real local demo

The local environment uses three foreground terminals. It requires Docker,
Node.js, and npm; no host Java or Maven installation is required.

### 1. PostgreSQL

```sh
docker run --rm \
  --name enrola-java-backend-build-postgres \
  -e POSTGRES_HOST_AUTH_METHOD=trust \
  -e POSTGRES_USER=enrola \
  -e POSTGRES_DB=enrola \
  -p 127.0.0.1:55432:5432 \
  postgres:15-alpine
```

### 2. Spring Boot

From the repository root:

```sh
docker run --rm \
  -p 127.0.0.1:4186:4186 \
  -e ENROLA_DATABASE_URL=jdbc:postgresql://host.docker.internal:55432/enrola \
  -e ENROLA_DATABASE_USER=enrola \
  -v /tmp/enrola-java-backend-build-m2:/root/.m2 \
  -v "$PWD/backend":/workspace \
  -w /workspace \
  maven:3.9.11-eclipse-temurin-21 \
  mvn --batch-mode spring-boot:run \
  -Dspring-boot.run.profiles=local-demo \
  -Dspring-boot.run.arguments=--server.address=0.0.0.0
```

### 3. React

```sh
npm install
npm run dev -- --port 4175
```

Open `http://127.0.0.1:4175/`. Importing Maya is deliberately the start action:
the first eligible outbound is sent immediately. Each later progression
control injects a deterministic inbound event at the local provider boundary;
Java decides whether another outbound or booking completion is legal.

The URL receives a `conversation` identifier. Refreshing the page reads that
conversation from PostgreSQL rather than reconstructing it in the browser. Stop
and restart only the Spring process while PostgreSQL remains running to verify
restart persistence.

## Architecture

```text
React ConversationGateway
        |
        v
Spring MVC DTOs
        |
        v
LeadConversationService
        |
        +--> pure Conversation aggregate
        +--> JdbcConversationRepository + PostgreSQL
        +--> deterministic ConversationModelGateway
        +--> deterministic OutboundMessagePort
        `--> separately invoked ConversationEvaluator
```

Flyway owns the SQL schema. `JdbcConversationRepository` uses explicit
`JdbcClient` statements, optimistic conversation versions, ordered message
appends, and immutable evaluation snapshots. Local-demo controllers and
fixtures exist only under the `local-demo` Spring profile.

The reviewed HTTP contract is
`backend-spec/contract/conversation-api.yaml`. The frontend types in
`src/lib/conversationGateway.ts` are hand-checked against it and exercised by
focused gateway and full browser tests.

## Verification

Frontend checks:

```sh
npm run check
```

Backend checks, including PostgreSQL migrations, full-context HTTP scenarios,
and a fresh-application-context restart test:

```sh
docker run --rm \
  -e TESTCONTAINERS_HOST_OVERRIDE=host.docker.internal \
  -v /var/run/docker.sock:/var/run/docker.sock \
  -v /tmp/enrola-java-backend-build-m2:/root/.m2 \
  -v "$PWD/backend":/workspace \
  -w /workspace \
  maven:3.9.11-eclipse-temurin-21 \
  mvn --batch-mode test
```

With PostgreSQL, Spring, and Vite running:

```sh
ENROLA_URL=http://127.0.0.1:4175/ npm run test:browser
```

The browser test creates its own deterministic conversations. Stop local
processes with `Ctrl-C`; the PostgreSQL container uses `--rm` and owns no
non-task volume.

## Explicit boundaries

This Build has no real model call, SMS delivery, CRM, calendar integration,
authentication, multi-tenancy, billing, deployment, or production service.
`ConversationModelGateway` has deterministic implementations only.

No OAuth token is copied, read, stored, exposed, or logged. No private ChatGPT
endpoint is called. The separately bounded future login and official Codex App
Server direction is documented at
`backend-spec/follow-ups/chatgpt-device-code-login.md`; none of it is
implemented here.

The quality scores remain deterministic fixtures. Their separate source,
version, invocation, storage, and lack of workflow authority are proved; their
real-world validity is not.
