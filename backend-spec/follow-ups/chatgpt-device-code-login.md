# Follow-up: managed ChatGPT device-code login through the Codex App Server

Status: documented follow-up only
Build status: not implemented
Reference reviewed: Voyager Shell at `/Users/isaac/the-workshop/voyagershell`

## The boundary in one sentence

Carry over Voyager Shell’s user-facing device-code sequence, but do **not**
carry over its transport or token ownership. Enrola may later ask the official
local Codex App Server to run managed `chatgptDeviceCode` login; Enrola itself
must never exchange, receive, store, refresh, inspect, expose, or log the
resulting OAuth tokens.

That distinction is load-bearing. Copying Voyager Shell’s login shape is useful.
Copying its model transport would breach the approved backend Spec.

## What Voyager Shell establishes as useful precedent

The following files were read critically:

- `app/api/connections/codex/device/route.ts`
- `app/api/connections/codex/device/poll/route.ts`
- `app/connect/page.tsx`
- `lib/models/codex.ts`

They demonstrate a clear device-code experience:

1. start a login request;
2. return a short `user_code`, verification URL, and polling interval;
3. show the code and send the user to OpenAI for approval;
4. poll while approval is pending, with cancellation and expiry behavior;
5. perform the approval completion away from the browser;
6. return only a connected outcome to the browser.

Voyager Shell’s comments also explain why the start response is not itself a
credential. The `device_auth_id` and `user_code` pair grants nothing until the
user approves it at OpenAI. Its UI handling is good precedent too: an explicit
prerequisite, a readable code, restrained polling, an expiry path, retry, and a
plain connected state.

Those interaction principles can inform a future Enrola login screen.

## What is explicitly excluded

Voyager Shell does two things the Enrola Spec forbids:

- it calls the undocumented private ChatGPT backend at
  `https://chatgpt.com/backend-api/codex`;
- it completes the OAuth exchange itself and holds access, refresh, and ID
  tokens in application storage.

Neither behavior is precedent for Enrola. Enrola must not copy the private
backend base URL, compatibility middleware, bearer-token request path, token
exchange, refresh flow, token metadata parsing, or encrypted application token
store from `lib/models/codex.ts`.

“Server-side” is not a sufficient credential boundary here. Voyager Shell keeps
the token away from its browser, but its application server still owns the
token. The approved Enrola boundary is stricter: the official Codex App Server
owns the managed ChatGPT login and token lifecycle, while both the Java
application and React browser remain token-blind.

## Approved future attachment point

The adapter would attach behind the existing application port:

```text
LeadConversationService
    -> ConversationModelGateway
        -> future CodexAppServerModelGateway
            -> local `codex app-server` child process
```

No domain, workflow, controller, persistence, or React code should move when
that adapter is added. `ConversationModelGateway` continues to return only a
structured proposal:

- a closed reply interpretation;
- `CONTINUE_CONVERSATION`, `OFFER_BOOKING`, or `COMPLETE_BOOKING`;
- a draft only when the purpose requires an outbound.

The aggregate remains the sole authority for consent, STOP, legal state,
booking movement, and send eligibility. App Server events and model output are
untrusted input until the adapter validates them against the closed schema.

The independent evaluator remains a different port. If it later uses the App
Server too, it needs a separate thread, configuration, prompt and evaluator
version, output schema, and persisted evidence path. It must not be folded into
the generator adapter.

## What the approved Spec already researched

The approved Spec records these current App Server facts:

- documented stdio JSONL is the default local transport;
- the client must perform the `initialize` request and `initialized`
  notification handshake before normal work;
- turns support a strict output schema, which is where the model proposal shape
  should be enforced;
- managed login is initiated with `account/login/start` and
  `type: chatgptDeviceCode`;
- Codex owns persistence and refresh of managed ChatGPT tokens;
- external-token mode is experimental and excluded;
- WebSocket transport is experimental and unsupported for this design.

The future adapter must generate or verify its protocol and output types against
the exact installed App Server version. A remembered schema or a private HTTP
emulation is not an acceptable substitute.

## Candidate user flow

If Enrola eventually needs an explicit login surface, the experience can follow
Voyager Shell’s useful half:

1. Java starts or connects to the local App Server over stdio.
2. Java completes the App Server initialization handshake.
3. Java asks App Server to start managed `chatgptDeviceCode` login.
4. React receives only the display-safe code, verification URL, polling
   cadence, expiry information, and non-sensitive status.
5. The user approves at OpenAI.
6. Java observes the App Server’s login completion event or documented status.
7. React receives `connected` or a bounded error. No token-shaped field exists
   in the Enrola HTTP contract, logs, database, or browser state.

Whether the safe display fields should pass through Java or be rendered by a
separate local connection surface remains a design decision. Either way, token
exchange and refresh remain entirely inside Codex.

## Acceptance boundaries for a later Spec

A separately approved implementation would need to prove:

- no private ChatGPT endpoint or direct OpenAI model HTTP client exists;
- no OAuth access, refresh, ID, or externally supplied token can enter an
  Enrola Java object, HTTP DTO, log event, database column, frontend type, or
  browser state;
- stdio process lifecycle and the initialize handshake fail closed;
- output-schema violations cannot reach the aggregate;
- STOP is still handled before the model adapter is invoked;
- model unavailability returns the approved dependency failure without
  inventing a send;
- login cancellation, expiry, restart, and already-connected behavior are
  honest;
- the App Server version used by the adapter is exact and supported;
- the deterministic gateway remains available for credential-free local tests,
  without becoming a compatibility wrapper around the real adapter.

## Decisions required before implementation

- Who is the actor who needs login: a local developer running the demo, or a
  future authenticated product user? The current Build has no authentication
  or multi-tenancy.
- Should App Server be spawned and owned by the Java process, or should Java
  connect to a separately supervised local process?
- What exact installed Codex/App Server version is supported, and how is
  protocol-schema compatibility checked before startup?
- Which documented App Server notifications settle pending, connected,
  expired, cancelled, and failed login without application-side polling
  invention?
- What process shutdown, stderr redaction, timeout, and crash-recovery contract
  is required?
- Does the login display belong in the approved React product surface or in a
  developer-only local connection surface?
- Which separately configured generator model and evaluator model are suitable,
  and what human-reviewed calibration evidence is required before their output
  can inform the quality presentation?

Until those questions are decided in a new Spec Gate, the deterministic
`ConversationModelGateway` implementation remains the only implementation and
no login or model transport is built.
