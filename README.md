# Enrola

Enrola is a local conversation demo built with React, Java, Spring Boot, and
PostgreSQL. Import one fictional course lead, watch the conversation progress
automatically, and see a separate post-send quality assessment update beside
it.

The idea behind the system is deliberately strict:

> **Java owns the conversation's facts and legal transitions. The model may
> propose, never decide. Quality is observed after send and can never alter
> what was sent.**

That rule is visible in the product. Java decides whether a message is legal
and eligible to send, PostgreSQL keeps the conversation durable, and React
shows the backend's view. The default journey is fixed and account-free; an
optional Codex mode uses your own managed ChatGPT sign-in for real generation
and evaluation.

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

The fuller design is in [docs/architecture.md](docs/architecture.md).

## Run it in your browser

[![Open in GitHub Codespaces](https://github.com/codespaces/badge.svg)](https://codespaces.new/isaacasamoah/enrola-java-prototype?quickstart=1)

This opens the repository in a hosted development container with Node.js and
Docker-in-Docker. It does not start Enrola automatically: it is the same
three-process demo, using the quickstart commands below unchanged. Skip the
clone step because the codespace opens at the repository root, then continue
from `docker network create enrola-demo`.

Before starting React in terminal 3, run this Codespaces-only command in that
same terminal so Vite accepts the forwarded frontend host:

```sh
export __VITE_ADDITIONAL_SERVER_ALLOWED_HOSTS="${CODESPACE_NAME}-4175.${GITHUB_CODESPACES_PORT_FORWARDING_DOMAIN}"
```

Then run the terminal 3 block below. The first boot takes longer while Docker
pulls the PostgreSQL and Maven images. When Vite is ready, open **Enrola
frontend** from the codespace's **Ports** tab.

## Five-minute local quickstart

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
lead**. Java immediately processes the first eligible proposal and sends only
after the conversation accepts its text. Each later control supplies a fixed
reply; Java decides whether another send is legal.

The URL gains a `conversation` identifier. Refreshing reads that conversation
from PostgreSQL. If you restart only Spring Boot while PostgreSQL keeps running,
the same URL restores the same conversation.

Stop the three processes with `Ctrl-C`, then remove the demo network:

```sh
docker network rm enrola-demo
```

## Try real messages with Codex

Set `ENROLA_GENERATION_PROVIDER=codex` to replace the fixed generator and
quality example with real generation and post-send evaluation through the
official Codex App Server. It uses your own ChatGPT account, machine, and quota;
Enrola does not handle an API key or store your managed sign-in credentials.

In this mode, you play Maya: write a reply or use a quick-reply prompt, then
watch Enrola respond. `STOP` opts out immediately. A generation failure remains
visible and does not silently switch to the fixed local generator.

At backend boot, Codex mode pre-warms its generation App Server and a disposable
thread so the first click does not also pay process and thread startup.
Generation and post-send evaluation use independent owned App Server processes,
so a previous judge cannot hold the next generation request behind its
synchronized transport. If managed sign-in is absent, pre-warm logs the bounded
failure and the backend still starts; the first attempted import reaches the
existing visible unavailable state instead of crashing the application.

After Java records an outbound as `SENT`, the import or next-action response
returns with quality `PENDING`. React shows **Assessing…** with no score and
polls the durable conversation until the post-send assessment becomes
`AVAILABLE`, `PARTIAL`, or `UNAVAILABLE`. An interrupted pending assessment is
requeued after restart. Generation and evaluation durations are logged
separately for each turn.

With Java 21, Maven, and the Codex CLI available on the host, start the managed
sign-in from `backend/`:

```sh
export ENROLA_CODEX_WORKING_DIRECTORY="$(mktemp -d)"
mvn --batch-mode \
  org.codehaus.mojo:exec-maven-plugin:3.6.2:java \
  -Dexec.mainClass=com.enrola.conversation.adapter.out.codex.CodexDeviceCodeLogin
```

The helper reports whether sign-in already exists and shows a device URL and
one-time code only when needed. Once sign-in is available, start Spring on the
host so it can own the two local App Server processes:

```sh
ENROLA_GENERATION_PROVIDER=codex \
  mvn --batch-mode spring-boot:run \
  -Dspring-boot.run.profiles=local-demo
```

The quickstart PostgreSQL container can stay unchanged. Start React as before.
Stop Spring before removing the empty working directory with:

```sh
rmdir "$ENROLA_CODEX_WORKING_DIRECTORY"
```

This is intentionally a single-user, local demo. It accepts a documented
security limitation: structural read isolation of the agent turn was not
proved for the current integration. That must be resolved before any
multi-user, deployed, or production claim. The full decision is in the
[managed ChatGPT security record](docs/spec/codex-signin.md).

## Check the project

Run the frontend build and focused tests:

```sh
cd frontend
npm ci
npm run check
```

Run the Java test suite from the repository root:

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

The maintained browser journey and the opt-in real-model proving recipes are
documented in [the proof record](docs/proofs.md#verification-recipes).
The browser journey and focused layout probe both cover 1440, 1280, 1152, 1024,
900, 768, and 390 pixels with a no-horizontal-overflow assertion.

## Proof and honest limits

The default demo is deterministic and credential-free; its quality scores are
labelled fixtures and do not inspect the message text. Codex mode generates and
evaluates real messages using your own managed ChatGPT account, but those
scores are observations rather than validated measurements.

Real SMS, CRM, or calendar delivery, user identity, multi-tenancy, deployment,
scale, provider retry behaviour, production security, and production readiness
are out of scope. The Codex evaluator uses the same model behind a separate
judge prompt, so independence from shared blind spots is not claimed.

The work was specified, built against those records, independently reviewed,
and exercised through both automated and real interfaces. The
[full proof and limitation record](docs/proofs.md) maps the evidence and states
the exact boundary behind every claim.

## Repository map

```text
.
├── README.md
├── LICENSE
├── frontend/          React, TypeScript, Vite, and browser proof
├── backend/           Java 21, Spring Boot, Flyway, and PostgreSQL
└── docs/
    ├── architecture.md
    ├── proofs.md      proof map, verification recipes, and honest limits
    ├── spec/          design records and the HTTP contract
    └── evidence/      review and verification records
```

This is a focused demonstration repository. The MIT licence permits reuse; a
formal contribution process is intentionally out of scope.
