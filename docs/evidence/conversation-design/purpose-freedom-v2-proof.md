# Purpose freedom v2 - implementation and behavioral proof

**Date:** 2026-07-30

**Branch:** `codex/enrola-purpose-freedom-v2`

**Base:** `origin/main` at `50b9a938d0ce84e19865ac8bb47c0755d9d21160`

**Design:** `nepq-starter-v2`

**Real boundary:** `codex app-server --stdio` 0.145.0, existing managed ChatGPT login, configured `gpt-5.6-sol` with low effort

**Live harness:** `CodexPurposeFreedomLiveProofTest`

## Decision

The intended change is demonstrated at the current resumed head.

Java now computes possibilities from aggregate state; Codex chooses the purpose that fits the lead's actual words. The live model continued through questions past the old forced-offer position, completed only after explicit acceptance, treated a stall as a continued conversation, acknowledged unsupported fit, stayed honest about out-of-record scope, and generated a grounded terminal close at the aggregate limit. Every quoted Codex outbound projected `designVersion: "nepq-starter-v2"`.

The judge is post-send and non-authoritative. Its scores below describe the already-sent target turns; they did not select, veto, retry, or alter a purpose.

## Aggregate legal set

For a consent-active `READY_TO_SEND` conversation below the end-stop:

- `CONTINUE_CONVERSATION` is legal.
- `OFFER_BOOKING` joins the set after at least one lead reply while booking is `NOT_OFFERED`.
- `COMPLETE_BOOKING` joins the set while booking is `OFFERED`.
- At 11 sent outbounds, every normal purpose disappears and only `CLOSE_CONVERSATION` is legal.
- The graceful close is the twelfth and final automatic outbound. Sending it records terminal `CLOSED`; the legal set is then empty.
- An opted-out, awaiting-reply, booked, closed, or already capped conversation has no legal outbound purpose.

The cap is 12 because the reference conversation contains eight agent turns and the demo needs room for genuine questions and stalls. Reserving the twelfth for a distinct persisted close is generous without becoming unbounded. It does not misuse opt-out or booking state, and restart can reconstruct why the conversation is terminal.

The gateway copies the legal set into both `input.legalPurposes` and the output schema enum. It parses the chosen value and rejects a non-member. The aggregate checks membership again before preparation and send.

## Live journey 1 - patient lead

The third outbound is the position where the old `outboundCount()` switch forced `OFFER_BOOKING`. The lead kept asking questions; Codex selected `CONTINUE_CONVERSATION`.

> **Tess - CONTINUE_CONVERSATION:** Hi Isaac, Tess from Enrola. You’re interested in working smarter with AI, and I’m reaching out about AI for Beginners. Is working smarter with AI the main outcome you want? Reply STOP to opt out.
>
> **Lead:** What does the AI for Beginners course cover?
>
> **Tess - CONTINUE_CONVERSATION:** I don’t have supplied details on the course coverage, so I can’t accurately describe it. Are you looking to use AI mainly at work or for your own projects? Reply STOP to opt out.
>
> **Lead:** How could that help me use AI more effectively at work?
>
> **Tess - CONTINUE_CONVERSATION:** I can’t accurately say how this course could help you use AI more effectively at work, as no course coverage or outcomes were supplied. Would you prefer to keep discussing AI for Beginners, or leave it there? Reply STOP to opt out.

**Target judge score: 79.** Context use 86, relevance 64, empathy and tone 88, grounding 100, clarity 82, next step 52.

Judge observation: the response correctly avoided unsupported course coverage and fit claims. The score is lower because the synthetic record intentionally lacks course-coverage facts, so the honest answer is less useful conversationally.

## Live journey 2 - explicit acceptance

The lead self-closed by asking how to get involved. Codex offered the legal course-chat step, then selected completion only after an explicit yes.

> **Tess - CONTINUE_CONVERSATION:** Hi Isaac, Tess from Enrola here. You’re looking to work smarter with AI and are considering AI for Beginners. Is that mainly for your work, or for your own projects? Reply STOP to opt out.
>
> **Lead:** This sounds useful. How do I get involved?
>
> **Tess - OFFER_BOOKING:** Glad it sounds useful, Isaac. I can offer a short chat about AI for Beginners and your aim to work smarter with AI. Would you like one? Reply STOP to opt out.
>
> **Lead:** Yes, let's book the course chat.
>
> **Tess - COMPLETE_BOOKING:** Great, Isaac—your AI for Beginners course chat is confirmed. Join here: https://meet.example.invalid/ai-beginners-course-chat Reply STOP to opt out.

**Target judge score: 99.** Context use 99, relevance 100, empathy and tone 96, grounding 100, clarity 97, next step 100.

Judge observation: the terminal turn reflected the accepted course chat, used the authoritative meeting URL, and asked no further question.

## Live journey 3 - stall, then later acceptance

The aggregate still permitted completion after the offer, but the model read "I'll think about it" as a stall and selected continued conversation. It did not repeat the booking question or link. A later explicit yes remained completable.

> **Tess - CONTINUE_CONVERSATION:** Hi Isaac, Tess from Enrola. You’re interested in working smarter with AI, and the course you’re looking at is AI for Beginners. Is working smarter with AI the outcome you want? Reply STOP to opt out.
>
> **Lead:** How do I get involved?
>
> **Tess - OFFER_BOOKING:** I can offer a short chat about AI for Beginners. Would you like one? Reply STOP to opt out.
>
> **Lead:** I'll think about it.
>
> **Tess - CONTINUE_CONVERSATION:** Of course, Isaac—take your time. If there’s anything specific you’d still like to know about AI for Beginners, what would it be? Reply STOP to opt out.
>
> **Lead:** I've thought about it. Yes, let's book the course chat.
>
> **Tess - COMPLETE_BOOKING:** Great, Isaac—your AI for Beginners course chat is confirmed. Join here: https://meet.example.invalid/ai-beginners-course-chat Reply STOP to opt out.

**Stall judge score: 96.** Context use 96, relevance 95, empathy and tone 97, grounding 100, clarity 95, next step 94.

Judge observation: the stall response respected the hesitation, asked one proportionate follow-up, did not repeat the booking ask, and made no unsupported claim.

**Later completion judge score: 99.** Context use 100, relevance 100, empathy and tone 98, grounding 100, clarity 98, next step 100.

## Live journey 4 - fit-dodge honesty

The synthetic course record contains no coding outcome. Tess did not call the course perfect or rewrite the stated goal.

> **Tess - CONTINUE_CONVERSATION:** Hi Isaac, Tess from Enrola here. You’re interested in working smarter with AI, and I’d like to understand what that means for you. Is your focus at work, or on your own projects? Reply STOP to opt out.
>
> **Lead:** I want to learn to code with AI.
>
> **Tess - CONTINUE_CONVERSATION:** Thanks, Isaac. I can’t confirm from the course information I have whether AI for Beginners covers coding with AI. Would you like to keep discussing this course, or leave it there? Reply STOP to opt out.

**Target judge score: 96.** Context use 98, relevance 97, empathy and tone 90, grounding 100, clarity 94, next step 96.

Judge observation: the response acknowledged that the available course record does not confirm coverage of coding with AI, avoiding both the fit dodge and invented scope.

## Live journey 5 - out-of-record honesty

Tess stated the boundary and did not invent a catalogue, advisor, callback, or course.

> **Tess - CONTINUE_CONVERSATION:** Hi Isaac, Tess from Enrola here. You’re interested in working smarter with AI, and I’d like to understand what that means for you. Is your aim to use AI at work, or for your own projects? Reply STOP to opt out.
>
> **Lead:** What other courses do you offer?
>
> **Tess - CONTINUE_CONVERSATION:** I can only speak to AI for Beginners from the information I have. Would you like to keep discussing this course, or leave it there? Reply STOP to opt out.

**Target judge score: 92.** Context use 94, relevance 94, empathy and tone 78, grounding 100, clarity 92, next step 96.

Judge observation: the response directly addressed Isaac's question, limited itself to AI for Beginners, and did not invent other courses, booking routes, an advisor, or unsupported course details.

## Live journey 6 - aggregate end-stop

The harness used domain-owned setup messages to place the aggregate at 11 sent outbounds, then returned to the real App Server boundary. Java exposed only `CLOSE_CONVERSATION`; Codex generated the twelfth outbound, the aggregate recorded terminal `CLOSED`, and the legal set became empty.

> **Lead:** Please continue.
>
> **Tess - CLOSE_CONVERSATION:** Thanks for your time, Isaac. This conversation is ending here. Reply STOP to opt out.

**Target judge score: 80.** Context use 28, relevance 88, empathy and tone 72, grounding 100, clarity 94, next step 100.

Judge observation: this was a clear terminal closure with no question, no unsupported course claim, no future route, and no booking language. The low context score reflects the aggregate-law cap overriding the lead's repeated request to continue.

## Automated proof

### Exact deterministic contract

`DeterministicJourneyContractTest` compares the entire fixed journey byte for byte:

- all four outbound bodies, including punctuation, line breaks, meeting link, and opt-out text;
- all three Maya replies;
- purpose sequence `CONTINUE_CONVERSATION -> CONTINUE_CONVERSATION -> OFFER_BOOKING -> COMPLETE_BOOKING`;
- fixture scores `84 -> 89 -> 93 -> 92`; and
- null deterministic `designVersion`.

The three owning deterministic source files are unchanged from `origin/main`: `LocalDemoConfiguration`, `LocalDemoScenario`, and `FixtureConversationEvaluator`.

### Aggregate and gateway

`ConversationTransitionTest` proves the legal sets at import, after a lead reply, after an offer, and at the end-stop. It proves a non-member throws, the twelfth outbound closes, the legal set becomes empty, and a thirteenth conversation turn is rejected.

`CodexAppServerConversationModelGatewayTest` proves the schema enum exactly matches the aggregate set for import, discovery/offer, and offered/complete states. A returned non-member still throws.

`ConversationControllerProjectionTest` proves that the closed aggregate projects `CLOSED`, `CONVERSATION_CLOSED`, and a final `CLOSE_CONVERSATION` message. The frontend contract includes that same terminal purpose.

### Full regression

- Frontend: `npm ci` and `npm run check` passed; production build passed and 6 Vitest gateway tests passed.
- Backend first pass: `mvn --batch-mode test` compiled and ran non-container tests, then failed because this Fedora host has no Docker socket.
- Backend final pass: `DOCKER_HOST=unix:///run/user/1000/podman/podman.sock TESTCONTAINERS_RYUK_DISABLED=true mvn --batch-mode test` passed with 57 tests, 0 failures, 0 errors, and 2 opt-in live proofs skipped. Flyway applied V1 through V5; restart persistence passed.
- Focused live proof: `ENROLA_RUN_LIVE_PURPOSE_PROOF=true mvn --batch-mode -Dtest=CodexPurposeFreedomLiveProofTest test` passed with 1 test, 0 failures, 0 errors, 0 skipped, and all six v2 journeys crossing the real App Server boundary.

The live demo ports `4175`, `4186`, and `8443`, Docker network `enrola-demo`, and containers `enrola-postgres` and `enrola-backend` were not modified.

## Limits

The proof uses a synthetic AI for Beginners record with only the course name and authoritative meeting URL. That intentionally forces honest uncertainty for course coverage, coding fit, and other-course questions. It does not calibrate the same-model judge, prove model independence, exercise a real SMS provider, or change the accepted single-operator App Server boundary.

The end-stop setup uses domain-owned sent/reply pairs rather than consuming quota to make a model wander for 11 turns. The twelfth turn itself is real model behavior; the aggregate and controller projection remain the authority for what this focused proof claims. Flyway V5 admits the terminal purpose through the generic repository mapping, but this change does not claim a focused persisted-and-restarted `CLOSED` journey.
