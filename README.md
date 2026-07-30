# Enrola

Enrola is a local conversation demo built with React, Java, Spring Boot, and
PostgreSQL. Import one fictional course lead, watch an automatic three-turn
conversation progress, and see a separately produced quality assessment update
beside it.

The idea behind the system is deliberately strict:

> **Java owns the conversation's facts and legal transitions. The model may
> propose, never decide. Quality is assessed independently and can never alter
> what was sent.**

That rule is visible in the code. Consent, opt-out, send eligibility, booking
progress, messages, and evaluation linkage live in the Java domain. The React
client renders the backend's projection and owns only browser concerns such as
loading, focus, errors, and the conversation identifier in the URL.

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
        +-- Conversation aggregate -------- facts + legal transitions
        +-- ConversationRepository port --- PostgreSQL adapter
        +-- ConversationModelGateway ------ deterministic local adapter
        +-- ConversationEvaluator --------- deterministic, independent adapter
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
lead**. Import is intentionally the start action: Java immediately sends the
first eligible outbound. Each later control injects a deterministic reply at
the local provider boundary; Java decides whether another send or a terminal
transition is legal.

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

Backend tests, including Flyway migrations, HTTP scenarios, evaluator failure,
and restart recovery against PostgreSQL:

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

## What this does and does not prove

This repository proves that the intended authority boundaries can be expressed
cleanly in a small Java application and experienced through the real React →
Spring → PostgreSQL path. Its tests cover the legal transition matrix, STOP at
every supported stage, automatic sends, ordered persistence, migration from an
empty database, evaluator-failure isolation, and restart recovery.

It does **not** prove:

- real model generation;
- evaluator validity or calibration;
- real SMS, CRM, or calendar delivery;
- user identity, multi-tenancy, or production security;
- deployment, scale, provider retry behavior, or production readiness.

The only model and evaluator implementations are deterministic and local. No
credentials or external model calls exist in this repository. The quality
scores are fixtures: their independence and lack of workflow authority are
proved, but their real-world validity is not.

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
