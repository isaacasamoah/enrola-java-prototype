# Codex sign-in proof run

Date: 2026-07-30
Status: real generation observed; token-blind gate failed; runtime cleaned up

## What the run proved

The official local Codex App Server can own a managed ChatGPT login while
Enrola's Java backend asks it for one structured proposal through
`ConversationModelGateway`. A real outbound can reach the existing React
conversation without an explicit Enrola API key, OAuth exchange, or bearer
transport.

It did **not** prove the full gate decision. The App Server is a coding agent
with built-in command tools. The spike's read-only turn did not structurally
prevent those tools from reading the same local credential store App Server
owns.

## Protected resources

The live demo remained untouched:

- ports `4175` and `4186`;
- Docker network `enrola-demo`;
- containers `enrola-postgres` and `enrola-backend`.

The quest used only:

- frontend `127.0.0.1:4375`;
- backend `127.0.0.1:4386`;
- PostgreSQL `127.0.0.1:55456`;
- Docker network `enrola-codex-signin-proof`;
- container `enrola-codex-signin-postgres`;
- an isolated temporary App Server home.

Port `55446` was free at preflight but lost a bind race. The failed container
never started. The proof moved to `55456` rather than contesting another
process.

## Real managed login

The Java helper spawned `codex app-server --stdio`, completed the documented
initialize handshake, and called managed `chatgptDeviceCode` login. Isaac
approved the one-time display code at OpenAI. Java observed the matching
`account/login/completed` notification and a managed `chatgpt` account state.

No OAuth value was requested, printed, copied, or inspected. After proof, the
same Java client called `account/logout` successfully.

## Real browser generation

Setup:

1. PostgreSQL 15 ran in the quest container.
2. The packaged Java 21 backend ran on `4386` with
   `ENROLA_GENERATION_PROVIDER=codex`, the exact installed Codex command, and
   the isolated App Server home.
3. Vite ran on `4375` with its development proxy explicitly pointed at
   `http://127.0.0.1:4386`.
4. A controlled Chrome tab opened `http://127.0.0.1:4375/` and selected
   **Import CRM lead**.

Visible result:

> Hi Maya, thanks for your interest in the Diploma of Community Services. We
> understand you’re changing careers while working full time and prefer evening
> study. What would you most like to know about the course?

The browser also showed:

- `Sent automatically`;
- the unchanged independent evaluator at `84 / 100`;
- the evaluator summary and signal breakdown;
- the durable conversation locator in the URL.

This was one real App Server turn. The deterministic generator was not active
in that backend process.

## Process-dead failure

The proof identified the backend's one direct child by PID, parent PID, and
exact command `codex app-server --stdio`, then stopped only that child.

Observed after a fresh browser import:

- visible alert: `conversation generation is unavailable`;
- no lead or conversation shown;
- database conversation count stayed at one;
- no replacement App Server child appeared;
- the Java backend remained alive;
- no deterministic message appeared.

This settles the configured process-dead behavior: fail closed with the
existing 503 dependency response and roll back the import.

## Regression evidence

- Backend: 13 tests, 0 failures, 0 errors, 0 skipped. This is the base suite's
  11 tests plus two focused Codex gateway tests.
- Frontend: production build passed and 3 tests passed.
- Maintained browser journey: passed against the unchanged deterministic
  default at `1440 × 960` and `390 × 844`, including the complete journey,
  independent quality result, durable URL, keyboard focus indicator, no browser
  errors, and no horizontal overflow.

The maintained journey intentionally used the deterministic default after the
one real generation had settled feasibility; repeating full model turns at two
viewports could not change the gate decision.

## Token-blind observations and failure

- The child process environment is cleared and rebuilt from a small
  non-credential allowlist.
- No OpenAI API key or externally supplied token configuration exists.
- No authorization header, bearer transport, private ChatGPT URL, or
  application token DTO exists.
- No account or credential table exists.
- App Server stderr is not forwarded to application logs.
- Raw protocol error messages are not returned through HTTP.
- The isolated App Server home was never inspected.

Those checks were necessary but insufficient. `readOnly` still permits
filesystem reads by core command tools. The Java client accepted every App
Server JSON message into a generic queue and rejected a command item only after
`item/completed`; command-output deltas can arrive earlier. A prompt instruction
not to use tools is not a structural boundary.

No credential read was attempted. A later non-secret canary supplied the
current documented restricted-read shape with only an empty proof directory as
a readable root. Against exact binary `0.145.0`, two bounded `turn/start`
attempts did not acknowledge or complete. No command ran and no denied canary
appeared, but timeout cannot prove enforcement. The generated `0.145.0` schema
also omits the documented restricted `access` field.

The independent Spec Review therefore rejected the token-blind claim. The
unsafe adapter, its configuration, tests, and proof-only Vite seam were removed
from the retained branch rather than left as a dormant opt-in path.

## Cleanup

The frontend and both backend runs were stopped. The isolated App Server
account was signed out. The quest Postgres container and proof network were
removed. Ports `4375`, `4386`, and `55456` were free afterward.

The signed-out App Server home and temporary Java runtime were moved to macOS
Trash, so that cleanup was recoverable. The live demo containers remained
running on `enrola-demo`.

The generated schema and non-secret canary files were also moved to Trash after
the boundary review.
