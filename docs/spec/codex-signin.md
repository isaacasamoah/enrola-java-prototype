# Managed ChatGPT generation design record

Date: 2026-07-30
Status: proposed at Human Spec Gate
Scope: local, single-operator Enrola prototype

## Gate decision

Approve or reject this named design:

> **Managed Codex App Server adapter** — the Java backend owns one local
> `codex app-server` child, the App Server owns managed ChatGPT sign-in and the
> complete credential lifecycle, and Enrola asks it for one closed
> `ConversationModelGateway` proposal at a time.

Approval means this is the best justified direction for a later production
implementation pass. It does not approve a merge, deployment, multi-user
product, or release.

The feasibility question is no longer hypothetical: the spike generated a real
outbound through this exact path and rendered it in the existing browser
conversation.

## Intended experience

For the local operator:

1. The credential-free deterministic demo remains the default.
2. The operator explicitly selects Codex generation.
3. If no managed account is connected, a local connection helper starts the
   official App Server device-code flow.
4. Enrola displays only the approval URL, one-time display code, and bounded
   connection state.
5. The operator approves at OpenAI.
6. App Server reports connected; Enrola never receives an OAuth value.
7. Importing or progressing a lead generates one warm outbound grounded only in
   the supplied conversation facts.
8. If account, quota, protocol, schema, or process state is unavailable, the
   conversation does not advance and the UI says generation is unavailable.

The current spike proves steps 2–8 through a developer-only command-line login
helper. A React connection screen is intentionally not part of this gate.

## Architecture

```text
React
  |
  | existing conversation HTTP contract
  v
LeadConversationService
  |
  +-- Conversation aggregate          state and send authority
  +-- ConversationEvaluator           separate and independent
  |
  `-- ConversationModelGateway
        |
        +-- local deterministic adapter     default
        |
        `-- Codex App Server adapter        explicit opt-in
              |
              | stdio JSONL, exact v2 schema
              v
          codex app-server 0.145.0
              |
              `-- managed ChatGPT account owned by Codex
```

The attachment point is `ConversationModelGateway` and nothing else. The
aggregate, application service, controllers, persistence, and React
conversation contract do not know that Codex exists. The separate
`ConversationEvaluator` still runs after an already-sent outbound and retains
no generation authority.

## Authority and trust

- The aggregate still owns consent, STOP, legal status, booking movement, and
  send eligibility.
- The application still decides which purpose is legal before asking the
  model.
- The model returns data, not a command.
- The output schema permits exactly one requested purpose and two bounded text
  fields.
- The adapter validates the parsed result again before returning it.
- Any tool-like item, model reroute, invalid JSON, invalid schema, empty result,
  timeout, account failure, rate-limit state, or child-process exit fails the
  proposal.
- No generation error changes domain state or silently selects another
  generator.

## Configuration surface

The public clone remains deterministic:

```text
ENROLA_GENERATION_PROVIDER=local   # default
```

Codex is explicit:

```text
ENROLA_GENERATION_PROVIDER=codex
ENROLA_CODEX_COMMAND=/absolute/path/to/codex
ENROLA_CODEX_HOME=/path/owned/by/codex
ENROLA_CODEX_EXPECTED_VERSION=0.145.0
```

Optional model and effort overrides are validated against `model/list`:

```text
ENROLA_CODEX_MODEL=
ENROLA_CODEX_EFFORT=
```

`ENROLA_CODEX_HOME` is a path, not a credential. App Server owns everything
inside it; Enrola does not inspect that directory. Omitting it lets Codex use
its normal local home.

Request and turn timeouts are backend properties (`10s` and `90s` in the
spike), not secrets.

There is deliberately no `OPENAI_API_KEY`, OAuth-token, authorization-header,
external-token, or private ChatGPT URL configuration.

## Login design

The supported flow is only:

1. spawn and initialize App Server;
2. `account/login/start` with `chatgptDeviceCode`;
3. surface the response's display-safe approval URL and one-time code;
4. wait for the matching `account/login/completed`;
5. confirm a `chatgpt` account through `account/read`;
6. expose only connected, pending, expired/cancelled, or unavailable state to
   Enrola;
7. use `account/logout` for explicit sign-out.

Codex persists and refreshes its managed credential. Enrola does not implement
an exchange, refresh, token parser, token store, or bearer transport.

The spike's command-line helper is proof machinery. A later Build may give the
local developer a React connection surface, but that surface must preserve the
same response boundary and add explicit cancellation/expiry presentation.

## Generation request

Before each proposal, the adapter:

1. verifies the exact CLI version;
2. initializes the long-lived App Server if needed;
3. confirms a managed `chatgpt` account;
4. reads current account rate-limit state;
5. discovers and validates the selected model and effort;
6. starts one ephemeral read-only thread;
7. starts one turn with tools and integrations disabled.

The application JSON contains only:

```json
{
  "purpose": "CONTINUE_CONVERSATION",
  "lead": {
    "name": "Maya Chen",
    "course": "Diploma of Community Services",
    "situation": "Career changer working full time",
    "studyPreference": "Prefers evenings"
  },
  "state": {
    "consent": "ACTIVE",
    "conversation": "AWAITING_REPLY",
    "booking": "NOT_OFFERED"
  },
  "messages": [
    {
      "direction": "INBOUND",
      "body": "..."
    }
  ]
}
```

It excludes internal IDs, provider receipts, evaluations, prompt internals, and
all account information.

The strict result is:

```json
{
  "suggestedPurpose": "CONTINUE_CONVERSATION",
  "interpretedReply": "1–240 Unicode characters",
  "draft": "1–480 Unicode characters"
}
```

`suggestedPurpose` is an enum containing only the purpose already selected by
the application. The prompt asks for one concise, warm SMS, at most one
question, and no invented price, date, schedule, promise, availability, or
enrolment status.

The adapter maps outbound counts to the existing closed purposes, including
`COMPLETE_BOOKING` after an existing offer. That keeps the adapter compatible
with the separately progressing seven-message completion work without coupling
the quests.

## Lifecycle and concurrency

One Java backend owns one long-lived App Server child:

- access is serialized for this single-operator prototype;
- each proposal gets an ephemeral thread;
- stdout is parsed as JSONL;
- stderr is discarded rather than copied into application logs;
- shutdown closes stdin, waits briefly, then terminates only the owned child;
- a dead child makes the client unavailable until backend restart;
- there is no automatic respawn.

This is proportionate to the gate. Production supervision, concurrency, queue
policy, and per-user account isolation are not hidden inside the spike.

## Failure and fallback contract

When Codex is selected, all of these yield the existing HTTP 503 body
`conversation generation is unavailable`:

- App Server cannot start or is the wrong version;
- no managed ChatGPT account is connected;
- current account limits are reached;
- configured model or effort is unavailable;
- initialization or a request times out;
- the child process exits;
- App Server rejects or reroutes the turn;
- the turn attempts a tool-like item;
- the result is missing, malformed, or outside the schema.

The transaction rolls back. There is no invented send, partial conversation, or
deterministic fallback.

The local generator remains a separately selected adapter, not a compatibility
wrapper. To return to fixtures, the operator changes configuration and restarts
the backend knowingly.

## Clean-transition contract

Classification: **TRANSITION**. The selection boundary reshapes the current
single deterministic bean into two explicit adapters.

### Add

- App Server client and managed-login proof helper;
- Codex `ConversationModelGateway` adapter;
- focused adapter tests;
- research, proof, and gate records.

### Modify

- make the deterministic gateway conditional while preserving it as default;
- add the explicit generation configuration surface;
- allow the Vite development proxy target to be overridden for isolated proof;
- correct repository documentation that previously said no real generator
  existed.

### Delete

- nothing. The deterministic adapter is an intentional supported default, not
  legacy residue.

### Residue checks

- no private ChatGPT endpoint;
- no OpenAI API-key path;
- no OAuth access/refresh/ID-token DTO or persistence;
- no domain, application-service, controller, HTTP-contract, or migration
  dependency on Codex;
- no duplicate evaluator path;
- no automatic fallback or provider wrapper;
- no proof-only frontend product redesign.

## Frontend change

The approved frontend was not redesigned. `vite.config.ts` now accepts
`ENROLA_BACKEND_URL` for the development proxy and retains
`http://127.0.0.1:4186` as its default.

That small proof-only seam was necessary to run the quest frontend on `4375`
against the quest backend on `4386` without touching the live demo on `4186`.
No React component, style, product copy, conversation state, or HTTP contract
changed.

## Proof summary

The observed proof:

- completed managed sign-in through App Server;
- generated a real first outbound through Java;
- rendered it in the actual Enrola browser conversation;
- preserved the separate deterministic evaluator;
- stopped the owned App Server child;
- visibly failed a fresh import with the generic unavailable result;
- wrote no failed conversation and performed no fallback;
- passed 13 backend tests;
- passed the frontend production build and 3 tests;
- passed the maintained deterministic browser journey at desktop and phone
  widths;
- signed out and removed the isolated runtime.

Full evidence:

- [Research](../evidence/codex-signin/research.md)
- [Proof run](../evidence/codex-signin/proof-run.md)

## Alternatives rejected

- **OpenAI Platform API** — fails the subscription-meter and token-ownership
  brief.
- **Private ChatGPT backend** — undocumented, explicitly forbidden, and would
  require an Enrola-owned bearer path.
- **Voyager Shell transport** — useful interaction precedent, wrong credential
  boundary.
- **Per-conversation App Server process** — repeats lifecycle and initialization
  without improving the single-account boundary.
- **Silent deterministic fallback** — conceals failure and makes model proof
  dishonest.
- **Model-selected purpose** — gives a generator authority already owned by the
  application and aggregate.
- **Generation plus evaluation in one turn** — destroys the independent
  evaluator boundary.

## Honest limits

- The spike proves a local single-operator design, not multi-user identity or
  account isolation. That cannot change whether the named local design is
  feasible.
- It proves one successful real message, not tone calibration across a corpus.
  Calibration belongs to a later Build/Test decision and cannot invalidate the
  transport or token boundary.
- It did not exhaust real subscription quota or expire a live login. Official
  rate-limit fields and account preflight are implemented, while the real
  process-dead path proves the common fail-closed transaction behavior.
- It does not prove production supervision, scale, retries, or deployment.
  Those are explicitly outside this local prototype gate.
- It does not add a React login screen. The Java helper proves the official
  flow; productizing that interaction is a later approved implementation
  choice.
- Current plan inclusion and App Server protocol may change. A later Build must
  reverify official terms and deliberately update the exact supported CLI
  version.

None of these gaps requires a private endpoint, an Enrola token path, or a
different attachment point. They therefore cannot change the decision at this
gate.
