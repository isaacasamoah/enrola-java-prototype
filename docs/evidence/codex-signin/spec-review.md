# Managed ChatGPT generation — focused Spec Review

Date: 2026-07-30
Reviewer: one independent Codex reviewer
Base: `9af69f5cd049b581af6b86b9d2225f169bf0f461`
Final reviewed revision: `40944056f8f214263b7e38ebda46be60f1b985ef`
Verdict: **ready**

## Review scope

The reviewer read:

- the governing quest brief;
- the deleted historical device-code boundary at `b00d50c`;
- the exact implementation and documentation diff;
- the official research record;
- the observed proof run;
- the Markdown decision surface;
- the relevant existing architecture and source.

The review was limited to intent fidelity, official-surface sufficiency,
token-blind and private-endpoint hard bounds, the clean
`ConversationModelGateway` attachment, and unresolved decisions that could
change the Human Spec Gate. Future production hardening was excluded.

## Pass 1 — material gap

Target: `fc7b34ca48c03dac825111ce8312e68a1c7bfd71`

Verdict: **material gaps**

### Blocker: the generation turn was not structurally token-blind

The spike passed untrusted conversation text to a Codex coding-agent turn. Its
`readOnly` sandbox still allowed filesystem reads by core command tools.
Disabling optional tools and instructing the model not to use tools did not
enforce that boundary.

The Java client rejected an unexpected command item only at
`item/completed`. App Server can stream command output earlier, so a
prompt-influenced read of `HOME` or `CODEX_HOME` could have entered the Java
message queue before rejection.

Consequence: the proof did not establish the brief's “Enrola never receives a
credential value” invariant. Real message generation alone could not support
approval.

Smallest alignment requested: prove a documented restricted read boundary that
excludes the repository, home, and Codex credential store before any tool output
can reach Java, using non-secret canaries only.

No credential-reading reproduction was attempted.

## Reconciliation

Current official documentation describes restricted read access, but the exact
installed `0.145.0` generated schema omits that field. Two bounded non-secret
canary attempts did not acknowledge or complete their turns. That timeout was
not treated as enforcement proof.

The gate outcome changed from approval to rejection. The branch removed:

- the App Server client and gateway;
- the login proof helper;
- provider configuration;
- adapter tests;
- the proof-only Vite proxy seam.

Research, proof, architecture, and repository documentation were rewritten to:

- preserve the observed real login, generation, and process-dead facts;
- explain the pre-completion command-output path;
- reject exact installed `0.145.0`;
- forbid a private endpoint, API key, token copy, or instruction-only
  workaround;
- state the exact non-secret proof needed to reopen the design.

Final backend and frontend source are identical to the base revision.

## Pass 2 — final verdict

Target: `40944056f8f214263b7e38ebda46be60f1b985ef`

Verdict: **ready**

The reviewer found no remaining material gap:

> The unsafe adapter and every executable/configuration seam are absent;
> backend and frontend source are identical to base. The retained records
> honestly distinguish successful managed login/generation from the failed
> token-blind invariant, reject exact installed `0.145.0`, forbid
> private/API-key/token workarounds, and stop cleanly at a complete Human Spec
> Gate decision.

## Gate recommendation

Reject and stop at this exact version. A later Spec may reopen only after an
exact installed App Server schema and non-secret canary proof establish
restricted reads before any denied content can enter Java.
