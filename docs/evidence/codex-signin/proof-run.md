# Codex sign-in and generation proof run

Date: 2026-07-30
Status: restored-adapter evidence; signed out and cleaned up

Historical route note: this record describes the earlier fixed four-outbound
proof. Purpose freedom v2 retired `npm run test:browser:codex` because its turn
schedule was no longer a valid Codex contract. The current meaning-driven
App Server route and its explicit browser-coverage limit are documented in the
repository README and
[`purpose-freedom-v2-proof.md`](../conversation-design/purpose-freedom-v2-proof.md).

## Decision settled

The restored official Codex App Server adapter can own managed ChatGPT login
and generate the Enrola demo's complete four-outbound conversation through the
same React, Spring, aggregate, PostgreSQL, sender, and evaluator path as the
deterministic default.

This proof settles the bounded demo decision. It does not settle the original
structural-isolation objection. That objection, Isaac's explicit override, and
the accepted residual risk remain in the current
[decision record](../../spec/codex-signin.md).

## Protected resources and isolated setup

The live demo remained untouched:

- ports `4175` and `4186`;
- Docker network `enrola-demo`; and
- containers `enrola-postgres` and `enrola-backend`.

The restoration proof used only:

- frontend `127.0.0.1:4475`;
- backend `127.0.0.1:4486`;
- PostgreSQL `127.0.0.1:55466`;
- Docker networks `enrola-codex-adapter-restore-proof` and
  `enrola-codex-adapter-restore-build`;
- container `enrola-codex-adapter-restore-postgres`;
- an isolated App Server home; and
- a fresh empty working directory for every agent turn.

The installed CLI reported exactly `codex-cli 0.145.0`.

## Managed login

The Java helper spawned `codex app-server --stdio`, completed the documented
initialize handshake, and called managed `chatgptDeviceCode` login. Only the
documented approval URL and one-time display code were surfaced. Isaac approved
the code, the helper observed the matching successful completion notification,
and `account/read` confirmed a managed `chatgpt` account.

No OAuth value was requested, printed, copied, or inspected. The official App
Server owned the account state.

## Deterministic control

Before selecting Codex, the maintained deterministic browser proof passed on
the isolated stack at `1440 × 960` and `390 × 844`. It completed the
seven-message journey and separately exercised the deliberate `$499` refusal.
It also checked the exact opt-out ending, quality scores, completion
confirmation and link, durable URL, keyboard-visible focus, browser errors,
and horizontal overflow.

This established the unchanged default and a control result through the same
product surface.

## Subscription-backed browser journey

The backend then ran with:

- `ENROLA_GENERATION_PROVIDER=codex`;
- the exact installed Codex command;
- the isolated App Server home; and
- the fresh empty purpose-owned working directory.

The first complete attempt exposed a real product defect: the model returned a
sent `COMPLETE_BOOKING` proposal which asked for scheduling details and omitted
the supplied enrolment URL. Java's state transition was legal, but the visible
result contradicted the UI's confirmation-and-link claim.

Test returned that observation to Build. The constant developer contract was
made explicit for every Java-selected purpose:

- continue without implying a booking;
- offer a short course chat and ask whether the lead wants it; and
- for completion, confirm the accepted chat, include every supplied URL fact,
  and do not ask for more scheduling details or describe the booking as
  pending.

There was no fallback, hidden text substitution, or change to the aggregate's
hard rules.

The second subscription-backed attempt passed through the real browser:

- seven visible messages;
- four real Codex-generated outbounds;
- outbound purposes in exact order:
  `CONTINUE_CONVERSATION`, `CONTINUE_CONVERSATION`, `OFFER_BOOKING`,
  `COMPLETE_BOOKING`;
- every outbound persisted as `SENT`;
- every outbound ended with `Reply STOP to opt out.`;
- conversation state `BOOKING_COMPLETE`;
- booking state `ACCEPTED`;
- next action `COURSE_CHAT_ACCEPTED`;
- the supplied enrolment URL in the completion confirmation;
- the deterministic independent quality result at `92 / 100`;
- a durable conversation locator;
- keyboard-visible focus;
- no horizontal overflow; and
- no browser or page errors.

The run saved a full-page screenshot. Direct visual inspection shows the
rendered completion confirmation, supplied enrolment URL, `Sent automatically`
label, completed action, and `92 / 100` quality result. The maintained
`npm run test:browser:codex` harness asserts both that rendered DOM and the
backend projection without assuming deterministic model wording. Final Review
strengthened the harness after noticing that its first revision asserted
message count, purposes, opt-out endings, and URL only through the projection.
The strengthened DOM assertions then passed against the same completed React
surface in deterministic mode. The subscription-backed screenshot remains the
direct visible evidence for the Codex-rendered completion; no product code
changed after that run.

## Process-dead unavailable state

The proof resolved the backend's one direct child by PID, parent PID, and exact
command `codex app-server --stdio`. It stopped only that verified wrapper PID.
The wrapper and its native App Server child both exited; the Java backend
remained alive.

A fresh browser import then showed:

- visible alert `conversation generation is unavailable`;
- no lead or message rendered;
- no conversation locator;
- the import action still available;
- database conversation count unchanged at five;
- no replacement App Server child; and
- no deterministic fallback.

The maintained `npm run test:browser:codex-unavailable` harness captured this
visible state. This settles the adapter's process-death contract: fail closed,
roll back the attempted import, and require a backend restart to recover.

## Regression evidence

- Backend: 27 tests, 0 failures, 0 errors, 0 skipped.
- Codex refusal interaction: an unsupported `$499` proposal traversed the real
  Codex gateway, HTTP service, aggregate, PostgreSQL, sender probe, and
  read-back path; it persisted as `REFUSED` with zero sender attempts.
- Frontend: production build passed and 4 tests passed.
- Deterministic browser: complete desktop and phone journeys plus the visible
  deliberate refusal passed.
- Codex browser: complete four-outbound journey passed.
- Process-dead browser: visible unavailable state passed.

## Credential-boundary observations

- The child process environment is cleared and rebuilt from a small
  non-credential allowlist.
- No OpenAI API key or externally supplied token configuration exists.
- No authorization header, bearer transport, private ChatGPT URL, or
  application token DTO exists.
- No account or credential table exists.
- App Server stderr is not forwarded to application logs.
- Raw protocol errors are not returned through HTTP.
- The isolated App Server home was never inspected.

These observations prove that the implementation has no intentional credential
path. They do not prove structural read isolation for the agent turn at
`0.145.0`.

## Cleanup

The frontend and backend were stopped. The Java helper called the documented
App Server logout and reported managed ChatGPT sign-out complete. The proof
PostgreSQL container, both quest networks, the quest Maven cache volume, and
all three bound ports were removed or released.

The signed-out App Server home, empty working directory, and temporary Java
runtime were moved to macOS Trash without inspecting the App Server home, so
their cleanup remains recoverable. The protected live demo containers remained
running on `enrola-demo`.

## Earlier spike evidence retained

The recovered `fc7b34ca48c03dac825111ce8312e68a1c7bfd71` spike had already
proved one managed login, one real browser-generated outbound, and the same
process-dead failure shape on separate ports `4375`, `4386`, and `55456`.
That run was also signed out and cleaned up.

The later focused Spec Review correctly rejected the stronger
token-blindness-proof claim and deleted the executable adapter. The restoration
run above does not rewrite that history: it follows Isaac's narrower
single-user demo override and retains the unproved structural-isolation caveat.
