# Managed ChatGPT generation decision record

Date: 2026-07-30
Status: accepted for the bounded demo by explicit owner override
Scope: one user, one machine, one ChatGPT account, local Enrola demo

## Current decision

The official local Codex App Server adapter is part of the Enrola demo behind
an explicit opt-in:

```text
ENROLA_GENERATION_PROVIDER=local   # deterministic, credential-free default
ENROLA_GENERATION_PROVIDER=codex   # managed ChatGPT demo mode
```

The Codex mode exists because the agentic part is core to this demo and must run
against the operator's ChatGPT subscription allowance rather than an
application-owned API budget.

This is not a claim that the adapter is ready for another user, another machine,
deployment, or production.

## Decision history

### Original engineering decision: reject

The focused Spec Review rejected the working adapter at installed
`codex-cli 0.145.0`. That decision was correct for its original acceptance
criterion.

The App Server successfully:

1. ran as an owned `codex app-server --stdio` child;
2. completed the documented JSON-RPC initialization handshake;
3. completed managed `chatgptDeviceCode` login;
4. reported managed ChatGPT account and quota state without returning a token;
5. generated one schema-constrained proposal through
   `ConversationModelGateway`;
6. rendered a real outbound in the existing browser journey; and
7. failed closed after its child process was stopped.

The rejected claim was stronger:

> Real generation works, and structural isolation proves that no
> prompt-influenced agent turn can make credential material cross into the
> Enrola process.

That proof did not exist. App Server is a coding-agent runtime with built-in
command tools. `readOnly` prevented writes but did not prove restricted
filesystem reads at the exact installed version. Rejecting unexpected tool
items after completion would also be too late to prove that earlier streamed
command output had never crossed the stdio boundary.

No credential-reading reproduction was attempted. Doing so would have violated
the conduct boundary rather than proved it.

The adapter was therefore deleted from the rejected Spec branch. That was a
sound clean transition, not failed implementation work.

### Isaac's demo-scope override: restore

Isaac explicitly overrode that gate for this demo:

> The agentic part is core to this demo and must run on his subscription
> budget; the token-blindness proof requirement is dropped for the demo; refine
> the boundary over time.

This changes the proof obligation, not the facts learned by the review and not
the adapter's conduct rules.

## Accepted residual risk

The accepted boundary is exact:

- one user;
- Isaac's own machine;
- Isaac's own ChatGPT account;
- the official App Server owns credential persistence and refresh;
- Enrola has no code path that requests, extracts, stores, logs, prints, or
  transmits a token; and
- structural isolation of the agent turn is **not proved at `0.145.0`**.

The last point is a real residual risk. Model instructions, a read-only sandbox,
disabled integrations, and post-item rejection narrow behavior but are not a
proof that built-in agent tools cannot read outside an intended empty working
directory. The demo accepts that caveat; it does not relabel it as safe.

## Conduct rules that still apply

The override does not permit a workaround:

- use only the official documented App Server protocol;
- never call a private or undocumented ChatGPT endpoint;
- never add an OpenAI API key, bearer transport, external-token mode, or
  Enrola-owned credential store;
- never read, inspect, copy, log, print, or transmit a credential value;
- expose only display-safe state, the documented device approval URL, and the
  one-time user code;
- discard App Server stderr rather than forwarding it to application logs;
- return bounded generic dependency errors to the HTTP and browser surfaces;
  and
- fail closed with no deterministic fallback when Codex was explicitly
  selected.

## Architecture

```text
React
  |
  | existing conversation HTTP contract
  v
LeadConversationService
  |
  +-- Conversation aggregate
  |     legal purpose + pre-send hard rules + durable refusal
  +-- ConversationEvaluator
  |     post-send only, no workflow authority
  |
  `-- ConversationModelGateway
        |
        +-- deterministic local adapter     default
        |
        `-- Codex App Server adapter        explicit opt-in
              |
              | documented JSONL over stdio
              v
          codex app-server 0.145.0
              |
              `-- managed ChatGPT account owned by Codex
```

The model adapter proposes only:

- one outbound purpose from the exact aggregate-computed legal set;
- one bounded interpretation; and
- one bounded draft.

The developer instructions now preserve two explicit owners. Engineering's
Java safety contract defines the untrusted-data boundary, each legal purpose's
structural minimum, factual grounding, exact ending, length, and question-count
limits. The schema enum is the current legal set, and both gateway and aggregate
reject a non-member. In particular, `COMPLETE_BOOKING` must confirm the
already accepted course chat, provide every supplied constrained URL fact as
the meeting link to join, and must not ask for more scheduling details or
describe the booking as pending. A live Test run exposed this as necessary: the
purpose enum alone produced a legal completion without the visible meeting
link.

After that governing contract, Enrola composes the optional shared `## Voice`
section and each currently legal purpose section from the designer-owned
`conversation-design/default.md`. The design guides pacing and the model's
choice among legal possibilities; Java still owns possibility. The document is
trusted repository prose, never a runtime upload.
`ENROLA_CONVERSATION_DESIGN` permits a local file
override for design iteration, but malformed, missing, empty, duplicate, or
unknown sections fail Codex-mode context startup. The first-line version slug,
or a SHA-256 content fallback, is stored and projected as `designVersion` for
every Codex proposal. The deterministic generator does not read the document
and has no design version.

The aggregate remains the final authority. Conversation design does not bypass
or replace its hard rules, and a conflict is resolved in favor of the Java
safety contract.

The current `CourseRecord`, state, prior message text, and exact required
opt-out ending are supplied as application-owned JSON. Internal identifiers,
provider receipts, evaluations, account information, and credentials are not.

## The pre-send boundary is provider-independent

Codex output does not receive a second or weaker path.

Every proposal, including `COMPLETE_BOOKING`, reaches
`Conversation.prepareAutomaticOutbound`. The aggregate checks the draft against
Java-owned course facts, exact opt-out wording, and placeholder rules before
the sender can run.

If any hard rule fails:

- the proposal is persisted as a `REFUSED` outbound with typed reasons;
- the sender and evaluator are not called;
- the conversation remains `READY_TO_SEND`;
- a refused completion leaves the booking offered rather than accepted; and
- there is no automatic retry.

The Codex interaction test injects an unsupported `$499` claim through the real
Codex gateway, HTTP service, aggregate, PostgreSQL, sender probe, and read-back
path. It proves the proposal is recorded and refused rather than sent.

## Managed login and generation

The helper uses the documented managed device-code flow:

1. start `codex app-server --stdio`;
2. send `initialize`, then `initialized`;
3. call `account/login/start` with `type: "chatgptDeviceCode"`;
4. display only `verificationUrl` and `userCode`;
5. wait for the matching `account/login/completed`; and
6. verify `account/read` reports a managed `chatgpt` account.

Enrola does not receive an OAuth value. Codex owns the account state. The
adapter also preflights current ChatGPT rate limits, discovers an available
model and reasoning effort, starts one ephemeral schema-constrained turn, and
settles only a completed final agent message.

## Failure behavior

With `ENROLA_GENERATION_PROVIDER=codex`, any of these makes generation
unavailable:

- no managed ChatGPT account;
- quota reached;
- wrong CLI version;
- unavailable configured model or effort;
- timeout or dead child process;
- malformed or unreadable conversation design at startup;
- protocol, JSON, or schema failure;
- model rerouting; or
- an unexpected tool item.

The existing generic dependency error reaches the browser and the transaction
rolls back. There is no silent local fallback and no automatic App Server
respawn.

## Path to lifting the caveat

The original reopen rule stays intact. A future revision may remove the
demo-only caveat only when all of these are true:

1. an exact installed App Server version generates a schema that includes the
   documented restricted read-access shape;
2. the turn has an empty, purpose-owned working directory;
3. the effective readable roots exclude the repository, user home, App Server
   credential store, and every other application path;
4. non-secret canaries prove an allowed read succeeds and denied reads fail
   before any denied content reaches Java;
5. command-output notifications are treated as a terminal failure without
   storing their payload; and
6. managed login, one real browser message, process-dead behavior, and the
   existing regression suite pass again at that exact version.

If the official surface cannot enforce that boundary, the caveat remains. An OS
wrapper, private endpoint, API key, token copy, encrypted Enrola store, or
model-instruction-only promise is not a substitute.

## Evidence and honest limits

- [Protocol and boundary research](../evidence/codex-signin/research.md)
- [Observed proof run](../evidence/codex-signin/proof-run.md)

The real journey proves subscription-backed generation through the official
local App Server and the ordinary Enrola product boundary. It does not prove:

- structural token isolation at `0.145.0`;
- model calibration or repeatable tone;
- multi-user account or process isolation;
- production supervision, deployment, retries, throughput, or scale;
- real SMS, CRM, or calendar delivery; or
- production security or readiness.

Those limits are accepted for this single-user local demo and remain blockers
for any broader claim.
