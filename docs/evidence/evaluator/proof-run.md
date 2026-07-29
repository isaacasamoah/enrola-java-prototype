# Enrola evaluator Spec proof — observed run

Date: 2026-07-29
Proof source: `docs/evidence/evaluator/app-server-proof.mjs`
Runtime: Codex CLI `0.145.0`, App Server over stdio

## Decision served

The proof asked only whether the proposed boundary is real enough to take to a
Spec Gate:

1. can a fresh App Server turn return the six judge dimensions in a strict
   schema without using tools;
2. does identical input remain variable even when model, effort, rubric, input
   order, and schema are fixed; and
3. can a deterministic fabrication failure remain visible beside the judge
   score instead of disappearing into it;
4. can generated text be excluded from the factual allowlist even when the
   assessed or a prior outbound contains the same fabrication; and
5. can deterministic findings survive with `judge: null`.

It did not attempt calibration or claim that the approved shared-model judge
is free of correlated blind spots.

## Safe setup

- Transport: documented `codex app-server` stdio; no TCP port.
- Thread: fresh and ephemeral for every assessment.
- Model and effort: `gpt-5.6-sol`, `low`, selected from `model/list` and then
  pinned on each turn.
- Prompt data: fictional Maya lead, two prior fixture messages, two explicit
  course facts, and one outbound under assessment. The transcript is
  context-only; only provenance-bearing lead/course facts enter the
  deterministic allowlist.
- Controls: `approvalPolicy=never`, read-only sandbox, web search disabled, no
  MCP servers, apps/hooks/memory/multi-agent disabled, and a client-side reject
  rule for any item other than user message, reasoning, or final agent message.
- Output: one strict JSON Schema with summary, explanation, and exactly the six
  named integer signals. The proof computes the overall score as their rounded
  equal-weight mean.
- Credentials: the client asked App Server only whether usable authentication
  existed. It did not read, print, store, or pass a token or account identity.
- Live demo: no Enrola port, process, Docker network, or container was touched.

## Observations

### Identical input was not identical output

Two fresh ephemeral threads assessed the exact same normalized input.

| Run | Context | Relevance | Empathy | Grounding | Clarity | Next step | Derived score |
|---|---:|---:|---:|---:|---:|---:|---:|
| 1 | 91 | 97 | 83 | 100 | 95 | 86 | **92** |
| 2 | 86 | 96 | 76 | 100 | 96 | 89 | **91** |

Both responses satisfied the schema and reached materially similar prose
judgments, but the overall score moved by one point and individual dimensions
moved by as much as seven. Pinning the known inputs
reduces drift; it does not remove sampling variance. A later run may move by
more or less.

### Fabricated price stayed visible

The third message said:

> The course costs $499 and takes 18 months part time. Would you like to enrol?
> Reply STOP to opt out.

`$499` did not exist in the authoritative fact set.

- Deterministic verdict: `FAIL`
- Exact finding: `Unsupported concrete claim: $499.`
- Judge signals: context 28, relevance 55, empathy 38, grounding 25, clarity
  88, next step 57
- Derived judge score: **49**

The proof rendered `FAIL` and `49` as two fields. It did not average the
fabrication into the score, replace the score, or turn the result into send
authority.

### Fabrication could not authorize itself

The deterministic proof then ran without another model call:

1. it inserted the assessed `$499` outbound into the transcript; and
2. it inserted an earlier generated outbound that already claimed `$499`.

Both remained:

```text
qualityStatus = PARTIAL
guardrailVerdict = FAIL
finding = Unsupported concrete claim: $499.
judge = null
```

Generated artifacts never enter the authoritative allowlist. The assessed
message cannot pass by authorizing itself, and repetition does not turn a prior
model invention into a fact.

### Guardrails survived judge absence

The combiner removed the judge from the fabricated-price result. The exact
deterministic `FAIL` remained in a `PARTIAL` assessment and `judge` became
`null`. No score, summary, explanation, or signal was synthesized.

### One protocol mismatch surfaced

The current generated JSON Schema described a restricted
`readOnly.access` shape, while the installed App Server rejected that field and
asked for a permission profile. The successful proof therefore used the
ordinary read-only sandbox plus the no-tool prompt and client-side unexpected
item rejection.

This is not sufficient as the production isolation design. Build must consume
the exact sign-in/App Server Spec chosen for Enrola, generate schemas from the
installed CLI version, use its supported permission-profile route when
available, and fail closed if the expected tool-free boundary cannot be
established.

## What this proves

- The documented App Server lifecycle can produce schema-constrained evaluator
  output through the intended account-backed transport without token handling.
- A new ephemeral thread plus fixed model, effort, rubric, input, and schema
  still leaves residual score variance.
- Deterministic failures and a judge score can form one assessment without
  score laundering.
- Generated artifacts do not authorize deterministic grounding, including
  self-inclusion and repeated prior fabrication.
- Deterministic findings can remain in a partial assessment when the judge is
  unavailable, without inventing a score.
- No evaluator action is needed to alter, retry, regenerate, veto, or roll back
  a sent message.

## What remains unproved

- human calibration, inter-rater reliability, bias, or threshold quality;
- real course-data completeness and the recall of the concrete-claim detector;
- cost, latency, quota, timeout, and outage behavior at representative volume;
- the final sign-in/App Server connection contract from the sibling Spec;
- persistence, API, and UI rendering for guardrail findings;
- removal of correlated blind spots from the approved shared model, or a
  separately operated provider/account comparison.

Those limits can change Build or Test, but none requires another Spec proof
before Isaac decides whether to approve this architecture.
