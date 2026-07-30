# Focused Spec Review — real Enrola evaluator

Date: 2026-07-29
Final verdict: `ready for human Spec Gate`

Historical record: the approved evaluator originally shared generation's App
Server transport. The latency-and-layout follow-on preserves the same-model and
no-authority claims but uses an independent client process so a judge cannot
delay a later generation request.

## Review targets

- Repository: `isaacasamoah/enrola-java-prototype`
- Branch: `codex/enrola-evaluator-spec`
- Base: `9af69f5cd049b581af6b86b9d2225f169bf0f461`
- First immutable target:
  `92b7b500ccbd412fae3a82773a6fb0a2083c2341`
- Corrected immutable target:
  `1e4097e68ea9a4111ea65c8f5d12488c079bee2a`
- Governing brief:
  `/Users/isaac/obsidian/projects/enrola/2026-07-29-real-evaluator-spec-brief.md`
- Isaac's settled independence decision: same model, account, and transport
  with a different judge prompt; claim task and structural independence, and
  state correlated blind spots.

The independent reviewer read the brief, decision, Spec, proof record, proof
source, current evaluator/aggregate/service, persistence, API/frontend
projection, authority tests, and relevant history. The reviewer did not edit
the worktree, run App Server, inspect credentials, or touch ports, networks, or
containers.

## First review — rework specification

The first target had two material findings.

### 1. Generated artifacts could authorize their own fabrication

The proposed deterministic allowlist included conversation text. If the
assessed `$499` outbound, or an earlier generated outbound containing `$499`,
appeared in that transcript, the detector could treat the invention as a
trusted fact.

Material consequence: the load-bearing deterministic layer would reproduce the
shared model's correlated grounding blind spot instead of covering it.

### 2. Judge failure discarded deterministic findings

The proposed flat `EvaluationResult` still required score, summary,
explanation, and six signals. If App Server failed, the application would drop
the guardrails and mark the whole result unavailable.

Material consequence: the deterministic layer depended on the same
model/account/transport failure domain it existed to compensate for.

First verdict: `rework specification`.

## Resolutions

### Provenance-safe grounding

The corrected Spec separates:

- untrusted assessment material: the assessed outbound and transcript; from
- authoritative facts: provenance-bearing lead and course records plus
  messaging policy.

No generated outbound can authorize a factual claim. Inbound lead text remains
untrusted until a separate Java-owned step explicitly promotes a fact with
provenance and scope.

The corrected proof added two direct cases:

- assessed outbound inserted into transcript; and
- `$499` repeated from a prior generated outbound.

Both retained:

```text
guardrailVerdict = FAIL
finding = Unsupported concrete claim: $499.
```

### Coherent partial assessment

The corrected contract keeps typed guardrails beside an optional all-or-nothing
`JudgeResult`.

- Judge succeeds: `AVAILABLE`, guardrails plus score/narrative/signals.
- Judge fails: `PARTIAL`, guardrails persist, `judge: null`, no score.
- Deterministic assessment cannot be trusted: `UNAVAILABLE`, no snapshot.

This preserves what Java actually established without fabricating qualitative
output and without granting either layer send authority.

## Final review

Material findings: none.

### Intent fidelity

- Evaluation remains post-send, observation-only, and incapable of vetoing,
  retrying, regenerating, altering, or rolling back delivery.
- Same-model independence matches Isaac's decision and is scoped to a separate
  judge task plus the already-proved structural boundary.
- Correlated blind spots are explicit and are the reason deterministic
  grounding is load-bearing.
- Fixture mode remains the honest no-account default.
- The possible pre-send gate remains separate aggregate work requiring Isaac's
  decision.

### Architecture judgment

The reviewer found the corrected design the best justified clean
implementation presented:

- two independently representable assessment axes;
- provenance-safe deterministic grounding;
- a coherent optional judge result rather than scattered null fields;
- explicit `AVAILABLE`, `PARTIAL`, and `UNAVAILABLE` states;
- inspectable model/prompt/rubric/guardrail versioning; and
- no evaluator workflow authority or compatibility residue.

### Checks

- exact target and clean worktree confirmed;
- `git diff --check`;
- `node --check docs/evidence/evaluator/app-server-proof.mjs`; and
- focused local reproduction of self-inclusion and prior-generated
  fabrication, both retaining unsupported `$499`.

### Non-blocking limitations

- the sibling App Server sign-in/permission contract has not landed;
- the authoritative course-data source has not been selected;
- the rubric is not calibrated;
- identical judge inputs still vary;
- persistence, API, and UI behavior remain proposed for Build/Test; and
- the current synchronous attachment can delay the request until timeout.

## Remaining human decision

Isaac must decide whether to open separate aggregate work for the recommended
high-confidence pre-send rules. Approving this evaluator Spec does not make
that decision and does not merge the two roles.
