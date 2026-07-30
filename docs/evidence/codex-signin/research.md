# Codex App Server research

Date: 2026-07-30
Decision served: whether Enrola can generate a real outbound through the
official local Codex App Server, charged to the operator's ChatGPT plan, and
what is and is not established about the credential boundary.

Labels are literal:

- **DOCUMENTED** means the claim comes from current official OpenAI material.
- **OBSERVED** means the claim was reproduced against the installed binary or
  the Enrola spike.
- **INFERRED** means it is the design judgment drawn from those facts.

**OBSERVED** — No private ChatGPT endpoint was called during this research or
proof.

## Subscription boundary

- **DOCUMENTED** — Codex is available through eligible ChatGPT plans by signing
  in with ChatGPT, and usage is governed by the plan's Codex limits. OpenAI API
  billing is a separate platform account and meter. Sources:
  [Using Codex with your ChatGPT plan](https://help.openai.com/en/articles/11369540-using-codex-with-your-chatgpt-plan)
  and
  [How can I move my ChatGPT subscription to the API?](https://help.openai.com/en/articles/8156019).
- **OBSERVED** — `account/read` on the signed-in proof App Server reported only
  a `chatgpt` account type, a plan type, and the `requiresOpenaiAuth` flag to the
  host. No OAuth value was requested, returned, or inspected.
- **INFERRED** — This design uses the operator's Codex allowance, not an Enrola
  API key or Enrola-owned API account. Availability and limits remain governed
  by the operator's current ChatGPT plan; “included” does not mean unlimited.

## Protocol and version

- **DOCUMENTED** — `codex app-server` is the supported local integration
  surface. Its default transport is newline-delimited JSON over stdio. The
  WebSocket transport is experimental and is not part of this design. The
  client must send `initialize`, receive its response, and then send the
  `initialized` notification before normal requests. Source:
  [Codex App Server](https://developers.openai.com/codex/app-server/).
- **DOCUMENTED** — A generation uses `thread/start`, then `turn/start`. The
  client observes item notifications and settles the request on
  `turn/completed`. `turn/start` accepts `outputSchema`; `model/list` supplies
  supported models and reasoning efforts. Source:
  [Codex App Server](https://developers.openai.com/codex/app-server/).
- **DOCUMENTED** — The CLI can generate protocol schemas for the exact installed
  version. The schema, not a remembered request shape, is the compatibility
  authority for a host integration. Source:
  [Codex App Server](https://developers.openai.com/codex/app-server/).
- **OBSERVED** — The installed command reported `codex-cli 0.145.0`.
  `codex app-server generate-json-schema` produced the v2 account, model,
  thread, turn, item, error, and rate-limit shapes used by the spike.
- **OBSERVED** — A Java `ProcessBuilder` host successfully exchanged one JSON
  object per line, completed the initialization handshake, discovered the
  default model and a supported low reasoning effort, started an ephemeral
  thread, started a schema-constrained turn, read the final agent message, and
  settled on `turn/completed`.
- **INFERRED** — The supported compatibility contract should be exact, not
  floating: this spike rejects any CLI version other than `0.145.0`. Supporting
  a newer version is a deliberate adapter update followed by schema and real
  proof, not an automatic assumption.

## Managed ChatGPT login

- **DOCUMENTED** — `account/login/start` with
  `type: "chatgptDeviceCode"` returns a login identifier, verification URL, and
  user code. Completion arrives as `account/login/completed`; account changes
  also surface through `account/updated`. `account/read` reports the current
  account state. Source:
  [Codex App Server authentication](https://developers.openai.com/codex/app-server/#authentication).
- **DOCUMENTED** — In managed ChatGPT mode, Codex owns credential persistence
  and refresh. External-token mode is a different, experimental integration and
  is excluded. Source:
  [Codex App Server authentication](https://developers.openai.com/codex/app-server/#authentication).
- **OBSERVED** — The Java proof helper asked App Server to start managed device
  login, displayed only the documented approval URL and one-time display code,
  waited for the matching completion notification, and then observed a managed
  `chatgpt` account state.
- **OBSERVED** — The generated login response and completion schemas expose no
  OAuth access, refresh, or ID token to the managed-mode host.
- **INFERRED** — Enrola may reproduce the useful device-code experience, and
  the App Server remains the credential owner. No Enrola DTO, database table,
  log event, browser state, or model request intentionally requests or carries
  a token-shaped value.

## Process, lifecycle, and concurrency

Historical record: these observations describe the original generation spike.
The latency-and-layout follow-on now owns separate generation and evaluation App
Server processes; generation retains the observed prewarmed lifecycle.

- **DOCUMENTED** — Stdio is a child-process transport, so the host owns process
  creation, stdin/stdout framing, and shutdown. Requests and notifications are
  correlated by JSON-RPC IDs and thread IDs. Source:
  [Codex App Server](https://developers.openai.com/codex/app-server/).
- **OBSERVED** — One App Server process served login, account preflight, model
  discovery, and generation. Graceful Enrola shutdown closed stdin and then
  bounded process termination. When that exact child was stopped, Enrola kept
  running and no replacement child appeared.
- **OBSERVED** — The spike serializes access to one long-lived App Server and
  uses one ephemeral, read-only thread per generated proposal. It disables web
  search, MCP servers, apps, hooks, memories, remote plugins, and multi-agent
  work for those threads.
- **INFERRED** — One process per backend is the smallest honest shape for this
  single-operator local prototype. A process per conversation would repeat
  initialization and fragment account/lifecycle ownership without adding a
  useful boundary. Multi-user account isolation, throughput, and supervision
  are separate future design problems.
- **INFERRED** — Crash recovery should be fail-closed and explicit. The spike
  refuses later requests until Enrola is restarted; it does not hide a broken
  process behind automatic respawn or a different generator.

## Account and failure semantics

- **DOCUMENTED** — `account/read` may return no account.
  `account/rateLimits/read` reports current windows and
  `rateLimitReachedType`. Failed turns carry structured `codexErrorInfo`,
  including usage-limit and authorization categories where available. Source:
  [Codex App Server](https://developers.openai.com/codex/app-server/).
- **OBSERVED** — A clean isolated App Server home returned no account before
  login. A generation attempt without login failed, but the installed binary's
  final turn classified the underlying authorization failure only as `other`.
- **INFERRED** — Enrola must preflight `account/read` and current rate limits
  instead of depending on the final turn's error label to distinguish
  not-signed-in or exhausted usage.
- **OBSERVED** — With Codex selected and its child stopped, the HTTP boundary
  returned the existing generic dependency result,
  `conversation generation is unavailable`. The transaction wrote no lead or
  conversation.
- **INFERRED** — There is no deterministic fallback when the operator explicitly
  selects Codex. Silent fallback would make a real-model demo look successful
  while running a fixture and would conceal an account, quota, protocol, or
  process failure.

## Credential-boundary evidence

- **OBSERVED** — The child environment is cleared and rebuilt from only
  `HOME`, `LANG`, `LC_ALL`, `PATH`, `TMPDIR`, and `USER`, plus the optional
  path-only `CODEX_HOME`. Credential-bearing environment variables are not
  inherited.
- **OBSERVED** — Source scanning found no private backend URL, authorization
  header, bearer path, OpenAI API-key path, or Java field that can carry an
  OAuth access or ID token.
- **OBSERVED** — The unchanged Flyway schema contains only lead, conversation,
  booking, message, and evaluation tables. No account or credential storage was
  added.
- **OBSERVED** — App Server stderr was discarded, raw protocol failures were
  not logged, and the browser received only the existing generic dependency
  error.
- **OBSERVED** — The isolated managed account was signed out through
  `account/logout` after proof. Its App Server home was then moved to Trash
  without inspecting its contents.
- **OBSERVED** — The App Server turn still has built-in command tools. At the
  exact installed version, the spike did not prove restricted filesystem reads
  or prove that a prompt-influenced command output could never cross the stdio
  boundary before Enrola rejected the tool item.
- **INFERRED** — Delegating managed credential ownership removes every
  intentional application token path, but it is not structural token-blindness
  proof for the agent turn at `0.145.0`.

## Sufficiency verdict

- **OBSERVED** — The documented surface generated a real message end to end
  through Java and the Enrola browser.
- **INFERRED** — The official documented App Server is sufficient for real
  generation in Isaac's explicitly accepted, single-user local demo. No private
  or undocumented ChatGPT endpoint is needed. The same evidence was
  insufficient for the original structural-isolation requirement; that
  requirement remains the reopen path for lifting the caveat.
