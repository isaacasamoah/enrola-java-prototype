# Enrola conversation demo

A local, deterministic frontend that lets an interviewer follow one mocked CRM lead through an autonomous SMS conversation while an independent quality read changes beside it.

## Run

```sh
npm install
npm run dev
```

Open the loopback address Vite prints. No account, credential, service, browser storage, or network integration is used.

## Share one file

```sh
npm run share
```

This creates `share/enrola-demo.html`, a single self-contained file with the demo’s CSS and JavaScript embedded. Open it directly in a browser from disk or send that one file to someone else; it needs no server, install step, account, credential, network connection, or external asset.

## What the demo proves

1. Import the mocked Maya Chen lead.
2. Generate each lead-aware outbound turn using the one visible progression control.
3. Observe every outbound turn marked **Sent automatically**, then the scripted reply.
4. Observe the separate independent quality read update with six signals, plain-language reasoning, and a thread summary.
5. Finish at the clear next step: a short course chat.

The UI is intentionally a happy-path mock. Refreshing resets it. It does not prove real CRM/SMS integration, an agent, evaluator validity, Java/Spring Boot, persistence, authentication, payment, or production policy controls.

## Structure

- `src/data/scenario.ts` owns the single deterministic lead and scripted turns.
- `src/lib/session.ts` owns legal import → automatic-send → reply progression.
- `src/App.tsx` renders the conversation and independent quality surfaces.
- `evidence/approved-static-proof/` preserves the Spec-approved static proof as non-runtime evidence.

The future integration boundary remains intentionally unimplemented: a frontend conversation gateway would speak to Spring Boot, and only a separately specified Java adapter could speak to the local Codex App Server. The browser never owns model authentication or tokens.

## Verification

```sh
npm run check
npm run test:share
```

Build and browser evidence for this implementation are recorded in `evidence/build-verification.md`. Sharing-artifact proof and its focused review are in `evidence/share-verification.md` and `evidence/share-implementation-review.md`. The approved design remains in `SPEC.md` and `spec.html`.
