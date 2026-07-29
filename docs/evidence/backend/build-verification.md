# Enrola backend Build verification

Date: 2026-07-29
Verdict: `ready for human Test Gate`

## Open questions for Isaac

None for this deterministic Build.

## Immutable tested source

- Repository: `isaacasamoah/enrola-java-prototype`
- Branch: `codex/enrola-java-backend-build`
- Approved Spec base: `5029fc62b0c10e62c66c833f4d2005afc0c1a0a0`
- Browser-tested source revision:
  `6de87b82cd09b2e28745b3b5e4261efb5b613495`

The commits after the browser-tested revision add only this evidence record and
the matching evidence-map status changes.

## Automated evidence

The frontend production build and three focused `ConversationGateway` tests
passed:

```sh
cd frontend
npm run check
```

The Java suite passed 11 of 11 tests against PostgreSQL 15 through
Testcontainers:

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

Those tests include the pure transition matrix, full-context HTTP journeys,
Flyway migration, evaluator-failure isolation, and recovery from the same
PostgreSQL database through two fresh Spring application contexts.

With PostgreSQL, Spring, and Vite running, the maintained browser journey also
passed at `1440 × 960` and `390 × 844`, including its keyboard-focus and
horizontal-overflow checks:

```sh
cd frontend
ENROLA_URL=http://127.0.0.1:4175/ npm run test:browser
```

## Directly observed browser evidence

The author drove the real React app in Chrome over loopback HTTP. This was not
inferred from response codes or automated tests.

### Interviewer journey

1. The empty client showed one `Import CRM lead` action and explained that
   import sends the first eligible outbound immediately.
2. Importing Maya visibly produced the opening message marked
   `Sent automatically` and an independently labelled quality score of `84`.
3. The three provider-boundary reply actions visibly produced scores `89` and
   `93`, six ordered conversation messages, and the terminal text
   `Maya is ready for a short course chat.`
4. No approval action or generator self-grading language appeared.
5. A normal reload restored the same completed thread from Java.
6. Spring was stopped and started again while PostgreSQL remained running.
   Reloading the same URL restored the same six messages, terminal course-chat
   outcome, and score `93`.
7. At a real `390 × 844` viewport, the same completed conversation and quality
   panel remained legible with `scrollWidth` equal to `clientWidth`.
8. The browser console contained no errors.

### Immediate opt-out

1. A fresh Maya import visibly sent the opening automatically.
2. The local provider boundary injected the explicit reply `  stop  `.
3. The response reported `OPTED_OUT`, inactive consent, two messages, and
   `DO_NOT_SEND`.
4. After reload, React visibly showed `Opted out`,
   `No further messages will send`, and a disabled `Lead opted out` control.
   No reply-progression control remained.
5. Spring was restarted again and the same terminal state returned unchanged.

Focused automation injects STOP at every supported non-terminal position. The
direct browser observation used the immediate position because it exposes the
policy outcome with the least ceremony.

### Evaluation independence

1. Spring was started with only the deterministic evaluator configured to
   fail.
2. Import and one reply still visibly produced two outbound messages marked
   `Sent automatically`.
3. React showed
   `Quality is unavailable for the latest turn. The sent conversation remains authoritative.`
   No quality score was rendered.
4. Before recovery the projection contained three messages, two sent
   outbounds, zero evaluations, and `qualityStatus: UNAVAILABLE`.
5. Spring was restarted with the normal independent evaluator and the
   re-evaluation boundary was invoked once.
6. The projection still contained the same three messages and two sent
   outbounds. It added one snapshot linked to the latest outbound with source
   `independent-evaluator`, version `local-demo-evaluator-v1`, and score `89`.
7. React then visibly showed the restored independent score while both
   automatic sent messages remained unchanged.

## Evidence-map movement

- The central architecture moved from an in-memory Spec proof to a proved
  deterministic PostgreSQL Build driven by the real React client.
- React integration moved from proposed to proved at desktop and phone widths.
- PostgreSQL persistence and restart recovery moved from proposed to proved.
- Evaluator failure isolation moved from proposed to proved; evaluator
  validity remains unproved.
- The model boundary remains deterministic and local. No external generation
  call was made.

## Honest limits

The Build proves the deterministic architecture and local product journey. It
does not prove real model generation, evaluator validity or calibration, SMS
or CRM delivery, authentication, multi-tenancy, deployment, scale, or
production behavior. The local-demo reply and re-evaluation routes are
deliberate test instruments, not production interfaces.

All task-owned local processes and containers were stopped after observation.
No external service or credential was used.
