# Frontend design record

Date: 2026-07-28
Status: implemented

This record captures the decisions behind Enrola's conversation surface before
the React client was built. The original static proof is preserved under
[`docs/evidence/frontend/approved-static-proof/`](../evidence/frontend/approved-static-proof/)
as historical design evidence; it is not a second runtime.

## Intent

Make one lead-aware automatic conversation immediately understandable while an
independent quality assessment explains why each outbound turn works. The
conversation is the hero. Quality is present beside it, but reads as editorial
feedback rather than an operations dashboard or a generator grading itself.

The interaction should feel calm, focused, and premium. One obvious action
advances the experience at a time. Normal outbound messages are automatic and
the interface never implies a human approval step.

## Boundaries

- One deterministic lead and one scripted happy path.
- React owns presentation and browser request state, not conversation legality.
- Java is the only frontend backend.
- Quality updates independently and cannot rewrite a message.
- Consent and opt-out are visible but visually quiet.
- The executable demo uses local deterministic adapters and needs no
  credentials or external services.
- Real delivery, user identity, payments, multi-tenancy, production policy,
  model quality, evaluator calibration, and deployment are outside this design.

## Chosen surface

A paired wide layout presents the conversation on the left and the independent
quality read on the right. The grid keeps that shape only while both cards fit
without overflow; at 1180 pixels and below, the same hierarchy stacks into one
column rather than inventing a different product. Text, quick replies, and the
reply row wrap or shrink inside their card at every width.

Alternative shapes were rejected:

1. A phone-only transcript made the quality surface feel secondary.
2. An operations dashboard over-emphasized policy and mechanics.
3. Inline explanations made evaluation look coupled to generation.

## Frontend boundary

```text
Conversation page
    |
    v
ConversationGateway
    |
    v
Spring Boot HTTP projection
```

The browser renders lead facts, ordered messages, booking intent, consent,
quality snapshots, and the next legal action exactly as returned. It keeps only
loading, error, focus, and URL-locator state locally.

The backend returns message and evaluation data separately. Every quality
snapshot carries its source and evaluator version so the UI can show that
provenance without implying authority over the conversation.

## Interaction invariants

- Importing the lead starts the first eligible send.
- Every outbound is labelled as sent automatically.
- Replies and messages remain in backend-defined order.
- Booking completion visibly includes the sent confirmation and its course-chat
  meeting link; the terminal state never replaces that outbound with silent status
  copy.
- The quality panel identifies an independent source.
- A newly sent Codex turn with no assessment renders **Assessing…** and no
  score; the client polls the durable projection only while that state remains
  pending.
- Quality failure leaves sent messages and conversation progress intact.
- STOP produces a terminal client state with no progression control.
- Refresh reads the same conversation by its URL identifier.

## Failure behavior

- Import failure leaves the empty state and exposes a retry.
- Progression failure preserves the current thread and reports the backend
  error without inventing progress.
- Evaluation failure preserves the sent message and shows quality unavailable.
- A terminal conversation removes or disables actions that are no longer legal.

## Evidence

The original browser proof settled the visual hierarchy, automatic-send
language, responsive stacking, and independent quality presentation. The
finished client then exercised the real React → Spring → PostgreSQL path at
1440, 1280, 1152, 1024, 900, 768, and 390 pixels. The maintained journey now
finishes with seven messages, the sent booking confirmation, and its fourth
quality snapshot. A focused layout proof also checks the Codex composer and
pending quality card at every one of those widths.

See:

- [`docs/evidence/frontend/browser-proof.md`](../evidence/frontend/browser-proof.md)
- [`docs/evidence/frontend/build-verification.md`](../evidence/frontend/build-verification.md)
- [`docs/evidence/backend/build-verification.md`](../evidence/backend/build-verification.md)
- [`docs/evidence/latency-and-layout/build-proof.md`](../evidence/latency-and-layout/build-proof.md)

## Honest limits

The proof uses one deterministic scenario. It demonstrates information design
and the implemented authority boundary, not the validity of the quality scores,
real provider behavior, production failure recovery, or a full accessibility
audit.
