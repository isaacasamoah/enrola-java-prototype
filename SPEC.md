# Enrola lead-conversation frontend Spec

Date: 2026-07-28  
Author: Codex goal side quest  
Status: ready for human Spec Gate  
Governing brief: `/Users/isaac/Documents/Codex/2026-07-28/realtime-voice-chat/work/enrola-ui-spec-brief.md`

> Build note — The approved static proof has now been migrated into the local Vite + React + TypeScript demo at the project root. Its original files remain in `evidence/approved-static-proof/` as historical Spec evidence only; they are not a second runtime. See `README.md` and `evidence/build-verification.md` for the current local run and proof record.

## Intent reflection

### Intended outcome

Make the product idea immediately compelling and legible: one mocked CRM lead becomes a natural autonomous SMS conversation, and a visibly separate quality assessment explains why each outbound turn is working. Isaac should be able to judge the frontend experience before any Java agent or evaluation harness is designed.

### Desired experience and taste

Calm, focused, human, and premium. The conversation is the hero. Quality is present and useful beside it, but it feels editorial rather than operational. The experience progresses with one obvious action at a time: import the lead, generate the first message, then advance through the scripted replies. Outbound messages send automatically; no normal-path approval is implied.

### Priorities

1. Make lead awareness and conversational progression visible.
2. Make the quality assessment visible, independent, and understandable in plain language.
3. Keep the proof deterministic, credential-free, and reliable.
4. Establish a frontend boundary that a future Java/Spring Boot backend can serve without dictating that backend now.

### Constraints and hard boundaries

- Frontend Spec and mocked frontend proof only.
- No Java/Spring Boot agent, agent integration, or evaluation harness implementation.
- No external APIs, credentials, token access, or private ChatGPT backend.
- Future model access is only through the official local Codex App Server. It owns device-code login and token persistence; neither frontend nor Java code handles OAuth tokens.
- Only two quiet policy facts appear: active consent and immediate opt-out.
- Normal outbound messages are automatic.
- Browser proof must use loopback HTTP and actual visual inspection.

### Non-goals

Real SMS or CRM connectivity, production policy controls, approval workflows, payments, multi-tenancy, production messaging, authentication, persistence, model selection, prompt design, Java domain design, and evaluation-harness design.

### Material human decision

Does this surface make the intended product compelling and legible enough to approve the frontend direction, or should the interaction, information hierarchy, or visual tone be reworked before agent and harness specs begin?

## Clean Cut classification

Verdict: `ADDITIVE`.

The project folder began empty and is not a Git repository. No existing symbol, path, behavior, configuration, documentation, caller, or visual surface is replaced.

- Add now: `prototype/index.html`, `prototype/styles.css`, `prototype/app.js`, `SPEC.md`, `spec.html`, and browser evidence.
- Modify now: none.
- Delete now: none.
- Old-surface evidence: a complete initial file scan returned no project files.
- Residue checks for this Spec: confirm no network calls, credential vocabulary in executable proof code, approval/send control, Java source, or harness source.
- Build-stage transition warning: if Build replaces the deterministic mock controller with a production data client, that later change is a `TRANSITION` and must delete the mock runtime path rather than preserve parallel modes in production code.

## Current-state research

The folder has no application, runtime configuration, tests, history, or project manual. The only current authority is the governing brief. The proof therefore uses browser-native HTML, CSS, and JavaScript to minimize dependencies and keep the gate artifact reliable.

### Suitable frontend architecture research

The central surface has modest state but multiple consequential transitions: lead imported, outbound sent, quality updated, inbound received, and thread complete. The proof can model these in a small deterministic controller. For production growth, a typed React/TypeScript client is recommended because component boundaries, explicit state transitions, accessibility, and contract-driven Java integration matter more than minimizing Build dependencies.

Recommended production path:

- Vite + React + TypeScript for a small standalone client.
- A `ConversationSession` reducer/state machine owns the ordered UI transitions.
- Presentation components render lead context, thread, progression controls, and quality.
- A `ConversationGateway` interface isolates frontend state from transport.
- The future Spring Boot adapter exposes stable JSON DTOs for lead import, session advance, messages, and evaluation snapshots.
- Quality snapshots carry evaluator provenance such as `source: "independent-evaluator"` so the UI never implies self-grading.
- For the local demo only, a future Java adapter may call the official local Codex App Server. The app server owns ChatGPT device-code authentication and token persistence. The browser never connects to it directly and no application layer reads its OAuth tokens.

No framework was added to the proof because framework choice is not the central claim and would add ceremony without improving the Spec Gate decision.

## Material claims and evidence map

| Claim | Protects | Implementation / documentation work | Evidence that settles it |
|---|---|---|---|
| **Central:** A person can understand and progress a lead-aware autonomous conversation while seeing independent quality feedback update beside it. | Intended outcome | Two-column conversation and quality surface; deterministic scenario controller; plain-language summary | Browser run: import Maya, generate three outbound turns, observe automatic-send labels, replies, scores, and final thread summary |
| The interface feels calm and premium rather than operational or compliance-heavy. | Taste | Editorial headline, restrained palette, generous spacing, minimal controls, quiet consent/opt-out row | Visual inspection at desktop and phone widths |
| The assessment does not read as agent self-grading. | Integrity boundary | “Independent quality read” label, separation from message generation, source explanation | Browser inspection of labels, order, and update timing |
| Normal outbound messages are automatic and never imply human approval. | Authority boundary | Generate/progress control with automatic-send copy; no approval-and-send path | DOM residue check plus observed message metadata |
| The proof is deterministic, local, credential-free, and usable without services. | Safety/reliability | Static assets and local scripted state only | Source scan, loopback run, network/console inspection |
| The frontend can later connect cleanly to Java without taking ownership of model authentication. | Future boundary | Document gateway/DTO boundary and Codex App Server ownership | Architecture review; no integration code in proof |

## Architecture

### Current

There is no pre-existing product surface.

### Proof architecture

`Browser interaction` → `deterministic scenario controller` → `conversation renderer` + `independent quality renderer`

The controller contains one mocked lead and three scripted stages. On each stage it appends an outbound message, updates a separate deterministic quality snapshot, then reveals the lead reply. All state is in memory and refresh resets the proof.

### Recommended Build architecture

`Conversation page` → `ConversationSession reducer` → `ConversationGateway` → `Spring Boot HTTP adapter`

The session reducer accepts typed events (`leadImported`, `outboundGenerated`, `evaluationReceived`, `leadReplied`) and produces render state. The gateway returns separate message and evaluation envelopes. Spring Boot is the only frontend backend. A later, separately specified Java agent adapter may cross from Spring Boot to the official local Codex App Server; the app server remains the exclusive owner of ChatGPT authentication and tokens.

### Invariants

- A lead must be imported before generation.
- Every displayed quality snapshot names an independent evaluator source.
- An outbound message appears as sent automatically, never awaiting approval.
- Evaluation can update after generation without controlling or rewriting the message.
- Consent and opt-out remain visible but visually subordinate.
- The browser receives no credential or model-authentication material.

### Failure behavior for future Build

- Lead import failure: keep the empty state and give one local retry.
- Generation failure: retain the thread, identify the failed step, and allow retry without duplicating a message.
- Evaluation failure: keep the sent message visible and mark quality temporarily unavailable; evaluation failure must not masquerade as message failure.
- Reply/poll failure: preserve the sent state and expose a restrained retry.

These behaviors are proposed frontend responsibilities. Retry/deduplication belongs only at unavoidable network boundaries and is not implemented in the static proof.

## Alternatives considered

### 1. Single-thread phone mockup with assessment below

More familiar as SMS, but it hides the defining quality surface and makes live comparison harder. Rejected because the quality feedback is material, not secondary documentation.

### 2. Operations-style dashboard with lead data, policy checks, and scorecards

Would expose more mechanics, but contradicts the taste and turns the interview demo into a policy/control product. Rejected.

### 3. Chat surface with an inline “why” disclosure on each message

Keeps one visual column, but makes the evaluator look like part of generation and weakens thread-level progression. Rejected.

### 4. Chosen: paired conversation and independent editorial quality read

It gives the conversation priority while keeping quality continuously visible and conceptually separate. On narrow screens, the same hierarchy stacks without inventing a different product.

## Proof of concept

### Coordinates

- Root: `/Users/isaac/Documents/Codex/2026-07-28/enrola-java-prototype`
- Entry: `prototype/index.html`
- Revision: unversioned local artifact (the project is explicitly not a Git repository)
- Run:

  ```sh
  cd /Users/isaac/Documents/Codex/2026-07-28/enrola-java-prototype
  python3 -m http.server 4173 --bind 127.0.0.1 --directory prototype
  ```

  Open `http://127.0.0.1:4173/`.

### Claims exercised

Central end-to-end interaction, visual tone, evaluator independence, automatic outbound behavior, responsive layout, and credential-free local operation.

### Expected interaction

1. Import Maya Chen from the mocked CRM record.
2. Generate the first outbound message and observe it marked sent automatically.
3. Observe the independent quality read appear with six signals, a score, plain-language reasoning, and a thread summary.
4. Progress through two more scripted replies.
5. Observe the final quality score and summary reflect that Maya accepted a short course chat.

### Limitations

- All lead, course, message, timing, reply, and score data is deterministic.
- No real agent, evaluator, Java service, CRM, SMS provider, persistence, latency, failure mode, model access, or accessibility audit is implemented.
- The quality categories and scores demonstrate information design only; they do not validate evaluation methodology.
- The proof tests one scripted lead and happy path. This is sufficient for the frontend direction decision but not agent or harness correctness.
- The project has no version-control safety net; the exact artifact is identified by paths and file hashes rather than a commit.

## Grow the proof after approval

1. Establish Vite/React/TypeScript production structure and preserve the approved visual language.
2. Extract the lead header, conversation thread, quality panel, and progression control as presentation components.
3. Encode the flow as an explicit `ConversationSession` reducer and typed domain contracts.
4. Implement a mocked `ConversationGateway` fixture for frontend development.
5. Add component tests for state order, automatic-send language, evaluator provenance, and error independence.
6. Add responsive and accessibility browser checks.
7. Document the Spring Boot DTO contract and failure semantics.
8. Only after separate Java-agent and evaluation-harness Specs are approved, replace the mock gateway in the local demo path with the Spring Boot adapter.

Documentation grows with the code: README run instructions, architecture boundary, DTO schema, accessibility behavior, failure states, and explicit Codex App Server authentication ownership.

Binary acceptance:

- The approved browser interaction is preserved at desktop and phone widths.
- No approval/send affordance exists.
- Quality provenance is visibly independent.
- Frontend source contains no token handling or private ChatGPT request path.
- The future Java adapter is behind the gateway and the browser cannot reach the app server directly.

## Outcome-focused proving recipe for Build

Actor: interviewer or product developer.  
Nearest real interface: the locally served frontend in a browser.  
Safe setup: fixture gateway, no credentials, loopback only.

1. Start the frontend from a clean checkout and open it at desktop width.
2. Import Maya and advance the complete scenario using only visible controls.
3. At every turn, observe exact message order, automatic sending, evaluator provenance, updated category explanations, and thread-level progression.
4. Repeat at phone width using keyboard navigation and reduced motion.
5. Simulate generation failure and evaluation failure separately; verify thread preservation and independent recovery.
6. Run type, component, accessibility, and network-boundary checks as structural support.

Failure decisions:

- Lost visual intent, confusing flow, approval implication, or self-grading implication returns to Build with screenshots and exact interaction.
- A disproved gateway/authentication boundary returns to Spec.
- A passing interaction proceeds to the human Test Gate with deterministic-fixture limitations explicit.

Cleanup: stop the loopback server; no external state exists.

## Spec Review

An independent, read-only focused review examined the frozen Spec and proof sources by SHA-256 hash.

Verdict: **ready for human Spec Gate**.

Material findings: none.

The reviewer found the intent faithfully preserved and the paired conversation/editorial-quality surface better justified than the credible alternatives. It found the deterministic static proof appropriately small and the recommended reducer, gateway, Spring Boot adapter, and local Codex App Server ownership boundaries clean.

Non-blocking limitations remain explicit: only the empty phone layout was visually inspected; the scenario is one deterministic happy path; evaluator validity, real services, failure recovery, and a full accessibility audit are unproved.

Review record: `evidence/spec-review.md`.
