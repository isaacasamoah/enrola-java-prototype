# Enrola Java backend Spec proof — observed run

Date: 2026-07-29  
Proof revision: `d153c1c0e949eb315de4b8b942acb06c92a7b9ce`  
Branch: `codex/enrola-java-backend-spec`

## Environment

- Maven/JDK image:
  `maven@sha256:6fdc855a6ed81d288ca7ca37ac6ff5e9308b612485c0801d70b25a858c83d237`
- Maven: 3.9.11
- Java: 21.0.9 in the proof container
- Spring Boot: 4.1.0
- Runtime: loopback HTTP on port 4186; deterministic `proof` profile
- External services and credentials: none

## Structural proof

Command:

```sh
docker run --rm --pull=never \
  -v /tmp/enrola-java-backend-spec-m2:/root/.m2 \
  -v /Users/isaac/Documents/Codex/2026-07-28/enrola-java-prototype:/workspace \
  -w /workspace/backend \
  maven:3.9.11-eclipse-temurin-21 \
  mvn --batch-mode test
```

Observed:

```text
Tests run: 4, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

The four full-context Spring MVC scenarios exercised:

1. mocked lead import automatically sends the first outbound and stores a
   separately sourced evaluation;
2. three replies reach `BOOKING_COMPLETE` with six messages and no approval
   transition;
3. `STOP` immediately changes consent to `OPTED_OUT` and creates no further
   outbound;
4. a reply after completion returns a conflict and cannot reopen the aggregate.

The first compile exposed a Spring Boot 4.1 detail: MVC test auto-configuration
is in the separate `spring-boot-starter-webmvc-test` starter. Adding that
documented test-only dependency made the same proof pass. This changed the
dependency declaration, not the architecture.

## Live HTTP proof actually inspected

The server was started in the same container image with Spring’s `proof`
profile, bound to `127.0.0.1:4186`. The response bodies were parsed and read;
the evidence did not rely on an HTTP status alone.

After `POST /api/v1/proof/scenarios/maya/import`, the observed body contained:

```json
{
  "status": "AWAITING_REPLY",
  "consent": {"status": "ACTIVE", "active": true},
  "firstMessage": {
    "direction": "OUTBOUND",
    "deliveryStatus": "SENT",
    "sendMode": "AUTOMATIC"
  },
  "latestEvaluation": {
    "source": "independent-evaluator",
    "evaluatorVersion": "fixture-evaluator-v1",
    "score": 84,
    "signalCount": 6
  },
  "nextAction": "WAIT_FOR_LEAD_REPLY"
}
```

After posting the approved frontend’s three Maya replies, the observed final
body contained:

```json
{
  "status": "BOOKING_COMPLETE",
  "bookingIntent": {"status": "ACCEPTED"},
  "messageCount": 6,
  "evaluationCount": 3,
  "outboundSendModes": ["AUTOMATIC", "AUTOMATIC", "AUTOMATIC"],
  "latestEvaluation": {
    "source": "independent-evaluator",
    "evaluatorVersion": "fixture-evaluator-v1",
    "score": 93,
    "summary": "Maya has moved from initial interest to a clear, comfortable next step."
  },
  "nextAction": "COURSE_CHAT_ACCEPTED"
}
```

After resetting the deterministic scenario and posting `" STOP "`, the
observed body contained:

```json
{
  "status": "OPTED_OUT",
  "consent": {"status": "OPTED_OUT", "active": false},
  "messageCount": 2,
  "evaluationCount": 1,
  "nextAction": "DO_NOT_SEND"
}
```

The two messages were the already-sent opening and the received STOP. There was
no second outbound.

## Visual-surface note

The installed browser-control surface selected Chrome but blocked both
`127.0.0.1` and `localhost` with `ERR_BLOCKED_BY_CLIENT`. No browser claim is
made for this JSON API. The allowed direct-HTTP route was used instead, and its
meaningful response fields were visually inspected in the terminal.

## What this proves

- The intended Java package boundaries compile and run in a real Spring
  application context.
- The aggregate, rather than the model fixture or controller, rejects illegal
  state transitions.
- Eligible outbound messages cross the sender port automatically.
- STOP is handled before the model gateway and immediately suppresses another
  outbound.
- Evaluation snapshots have a separate port, source, version, storage list, and
  response envelope from generation.
- The approved Maya copy and six-signal quality shape can cross an HTTP
  boundary suitable for the React client.

## What this does not prove

- Durable SQL persistence, optimistic concurrency, transaction behavior, or
  restart recovery.
- A real model, evaluator validity, Codex App Server integration, SMS/CRM
  delivery, authentication, or deployment.
- Network failure behavior, idempotency, provider retry semantics, throughput,
  security hardening, or production readiness.
- The final React-to-Spring integration; no frontend source was modified.

## Cleanup observed

The Spring process completed graceful shutdown, the proof container exited, no
container from the proof image remained running, and nothing listened on port
4186.
