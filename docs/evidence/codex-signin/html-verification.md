# Human Spec Gate verification

Date: 2026-07-30

Artifact: `docs/spec/codex-signin.html`

Verified blob: `68b34d90d448e5bb0df2a4936b5fe6b3d8d30002`

Parent decision revision: `40944056f8f214263b7e38ebda46be60f1b985ef`

## Surface

The standalone gate was served from the repository over loopback HTTP at:

```text
http://127.0.0.1:4395/docs/spec/codex-signin.html
```

Port `4395` was free before the proof and the temporary server was stopped
afterward. This verification did not bind or contact the live demo ports
`4175` or `4186`.

## Browser checks

Playwright `1.62.0` drove Chromium against the real rendered artifact:

- desktop at `1440 × 1000`;
- phone at `390 × 844`;
- initial architecture and real-message proof states;
- all architecture and proof tabs;
- left/right and End-key focus plus selection behavior;
- exact-resources disclosure;
- the print-only overall architecture and token-boundary proof state;
- horizontal overflow at desktop, phone, and print sizes;
- console and page errors; and
- every network request.

Observed result:

```text
PASS desktop 1440x1000
PASS mobile 390x844
PASS architecture and proof tabs
PASS keyboard focus and selection
PASS details disclosure
PASS print decision state
PASS no horizontal overflow
PASS no console or page errors
PASS no remote requests
```

The first true phone-size run exposed the immutable review hash expanding its
grid track. The gate was corrected with a wrapping code style and a bounded
review-grid child before the recorded passing run.

## Visual judgment

Desktop, phone, and print screenshots were inspected rather than inferred from
DOM assertions. The rendered hierarchy leads with the rejection, visibly holds
successful generation beside the failed token-blind invariant, makes deletion
part of the architecture story, and ends on the exact Human Spec Gate choice.
The phone layout reduces to a readable single column without clipping. The
print view removes interactive controls while exposing the overall architecture
and rejected token path.

The HTML contains no remote asset, analytics, form, or external-link dependency.
All retained links are local decision and evidence records.
