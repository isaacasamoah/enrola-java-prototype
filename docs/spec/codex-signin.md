# Managed ChatGPT generation decision record

Date: 2026-07-30
Status: rejected after focused Spec Review
Scope: local, single-operator Enrola prototype

## Gate decision

Reject the current **Managed Codex App Server adapter** at installed
`codex-cli 0.145.0`.

The decision is narrower than “App Server cannot generate Enrola messages.” It
can, and did. The rejected claim is the conjunction the brief requires:

> A real outbound is generated through the official local App Server **and**
> Enrola can never receive, inspect, store, expose, or log a managed credential.

Real generation passed. Structural token blindness did not.

No private endpoint, OpenAI API key, direct bearer transport, or application
token store was introduced as a workaround. The spike was removed after review.

## What worked

The official documented surface was enough to:

1. spawn one local `codex app-server --stdio` child from Java;
2. complete `initialize` / `initialized`;
3. start managed `chatgptDeviceCode` login;
4. let Isaac approve at OpenAI;
5. observe `account/login/completed` and managed `chatgpt` account state;
6. discover a model and supported reasoning effort;
7. start an ephemeral, schema-constrained turn;
8. return one proposal through `ConversationModelGateway`;
9. render the generated outbound in the existing React conversation;
10. preserve the separate deterministic evaluator;
11. fail a fresh import with the existing 503 response after the owned App
    Server process was stopped.

The visible real message was:

> Hi Maya, thanks for your interest in the Diploma of Community Services. We
> understand you’re changing careers while working full time and prefer evening
> study. What would you most like to know about the course?

This settles transport, managed login, subscription-backed generation, Java
framing, the application attachment point, structured output, and process-dead
transaction behavior.

## The material failure

App Server is a coding-agent runtime, not a tool-free text-completion endpoint.
Its turns include built-in command tools.

The spike used:

- a `readOnly` sandbox;
- `approvalPolicy: never`;
- an empty dynamic-tool set;
- disabled web search, MCP, apps, hooks, memories, remote plugins, and
  multi-agent work;
- developer instructions saying never to use tools;
- rejection of unexpected item types at `item/completed`.

That looks narrow but is not sufficient:

1. `readOnly` prevents writes; its default access still permits filesystem
   reads.
2. Disabling optional integrations does not disable core command tools.
3. Lead facts and prior messages are untrusted prompt input.
4. A prompt-influenced command could attempt to read `HOME` or `CODEX_HOME`,
   where App Server owns its managed account material.
5. App Server streams command output to the Java host before the final
   `item/completed`.
6. Rejecting the item at completion is therefore too late to guarantee that
   credential content never entered Enrola memory.

No credential-reading reproduction was attempted. Doing that would itself
violate the brief.

## Why the documented restricted-read shape does not rescue this revision

Current official App Server documentation describes the right kind of control:
a `readOnly` turn can declare restricted access, curated platform defaults, and
explicit `readableRoots`.

The exact installed `0.145.0` generated schema does not advertise that `access`
member. A non-secret canary supplied the documented shape with only an empty
proof directory readable and a separate denied canary path. In two bounded
attempts, `turn/start` neither acknowledged nor completed. No command ran and no
denied canary appeared, but a timeout is not proof that a boundary is enforced.

After the second same failure, the run stopped. Guessing a field works,
depending on model obedience, or adding post-output filtering would all turn a
hard invariant into hope.

## Architecture judgment

`ConversationModelGateway` remains the correct application attachment point:

```text
LeadConversationService
    -> ConversationModelGateway
        -> future compliant generator adapter
```

Nothing learned in the proof requires changing the aggregate, application
service, HTTP layer, persistence, or evaluator boundary. The application should
still choose the only legal purpose, while the model returns a bounded
interpretation and draft.

The rejected part is the local security boundary around the App Server turn,
not the ports-and-adapters placement.

## Configuration judgment

If a future exact binary proves restricted read enforcement, the smallest
honest selection surface remains:

```text
ENROLA_GENERATION_PROVIDER=local   # credential-free default
ENROLA_GENERATION_PROVIDER=codex   # explicit opt-in only after a new gate
```

The future adapter would also pin the exact CLI version and accept only
path-valued command/home configuration. It must not add an API-key, bearer,
external-token, or private ChatGPT URL path.

That configuration is **not retained now**. The repository has only the
deterministic local generator, so a public clone remains truthful and working.

## Fallback judgment

If a compliant Codex adapter is approved later, explicit Codex selection must
fail closed:

- no signed-in managed account → 503;
- quota reached → 503;
- unsupported binary/model/effort → 503;
- timeout, invalid JSON, schema violation, reroute, tool attempt, or dead
  process → 503;
- transaction rolls back;
- no deterministic fallback.

The real process-dead proof established that behavior. It is preserved as
design evidence, not executable configuration.

## Prompt and output judgment

The spike's proposed application JSON was appropriately small:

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

It excluded internal IDs, provider receipts, evaluations, account information,
and prompt internals.

The closed result shape also remains appropriate:

```json
{
  "suggestedPurpose": "CONTINUE_CONVERSATION",
  "interpretedReply": "1–240 Unicode characters",
  "draft": "1–480 Unicode characters"
}
```

`suggestedPurpose` permits only the purpose already selected by Java. This
protects workflow authority, but it cannot protect the App Server credential
store from its own core tools.

## Clean transition after rejection

Classification: **TRANSITION**.

The first review target contained a working feasibility spike. Once review
showed that it breached the required structural boundary, the final Spec branch
removed:

- the App Server client;
- the Codex `ConversationModelGateway` adapter;
- the managed-login proof helper;
- provider configuration;
- focused adapter tests;
- the proof-only Vite proxy override.

The retained change is documentation only:

- official research, with documented / observed / inferred labels;
- the real generation and failure evidence;
- the focused review;
- this rejection record and standalone gate.

There is no wrapper, dormant provider, token-shaped DTO, API-key path, private
endpoint, stale command, or frontend product change.

## What would justify a new Spec

A later attempt may reopen this only when all of these are true:

1. an exact installed App Server version generates a schema that includes the
   documented restricted read-access shape;
2. the turn has an empty, purpose-owned working directory;
3. the effective readable roots exclude the repository, user home, App Server
   credential store, and every other application path;
4. non-secret canaries prove an allowed read succeeds and denied reads fail
   before any denied content reaches Java;
5. command-output notifications are treated as a terminal failure without
   storing their payload;
6. managed login, one real browser message, process-dead behavior, and the
   existing regression suite pass again at that exact version.

If the official surface cannot enforce that boundary, the answer remains no.
An OS wrapper, private endpoint, API key, token copy, encrypted Enrola store, or
model-instruction-only promise is not an acceptable substitute.

## Proof and review

- [Research record](../evidence/codex-signin/research.md)
- [Observed proof run](../evidence/codex-signin/proof-run.md)
- [Focused Spec Review](../evidence/codex-signin/spec-review.md): review target
  `fc7b34c` found the token-read path material; reconciliation target
  `40944056f8f214263b7e38ebda46be60f1b985ef` passed with no material findings.
- [Human Spec Gate verification](../evidence/codex-signin/html-verification.md)
  covers desktop, phone, keyboard, print, overflow, console, network, and visual
  checks of the standalone artifact.

Verification before review:

- working spike backend: 13 tests passed;
- frontend production build and 3 tests passed;
- maintained deterministic browser journey passed at desktop and phone widths;
- real App Server generation and process-dead failure passed.

Final retained branch verification returns to the base suite because the unsafe
adapter and its two tests are deleted.

## Honest limits

- No credential access was reproduced. That is a deliberate safety boundary,
  not evidence that the path is safe.
- The current documentation suggests a future official solution, but installed
  `0.145.0` did not prove it. Version drift can change a later decision only
  after exact schema and canary evidence.
- One real message does not establish tone calibration. That question is
  downstream of the rejected security boundary.
- Multi-user identity, production supervision, scale, deployment, and real
  delivery remain out of scope. None is needed to reject this exact design.

## Human Spec Gate

The recommendation is **reject and stop**.

Do not proceed to Build, PR, merge, release, or deployment from this spike.
Approve only the recorded conclusion:

> Official managed ChatGPT login and real generation work, but the exact
> installed App Server does not prove Enrola's stricter token-blind invariant.
> The unsafe adapter is removed. A future exact-version attempt must prove
> restricted reads before it can return to this gate.
