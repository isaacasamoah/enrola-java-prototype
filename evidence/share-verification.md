# Share artifact verification — 2026-07-29

## Target

The local sharing artifact is `share/enrola-demo.html`. It is generated from the current Vite production build by `scripts/build-share.mjs`, which inlines the single compiled CSS and JavaScript assets into one HTML file.

## Observed proof

| Check | Outcome |
| --- | --- |
| `npm run share` | Built the React demo and wrote the self-contained `share/enrola-demo.html` artifact. |
| `npm run test:share` | Opened the artifact through `file:` in Chrome at 1440 × 900 and 390 × 844. Both journeys imported Maya, completed all three automatic sends and scripted replies, updated the independent quality read to 93, and ended at the short course chat. |
| Desktop visual capture | `evidence/share-desktop.png` shows the import control and paired conversation/quality workspace in the first viewport. |
| Direct-file browser checks | No console errors, no horizontal overflow, and no requests outside `file:` or `data:` were observed at either viewport. |
| `npm run check` | Type check, production build, and deterministic state-transition tests passed. |
| `npm run test:browser` | The locally served React demo still passed its desktop and phone browser journey. |

## Boundary checks

The artifact has inline CSS and JavaScript, a data-URI favicon, and no external runtime asset reference. The direct-file run made no network request. No credential, CRM, SMS, model, backend, authentication, payment, persistence, or approval/send flow was added.

## Retained limits

The share file is a deterministic local demo. It proves the interaction and presentation, not a real lead system, SMS delivery, evaluator methodology, Java/Spring behavior, network recovery, or a complete accessibility audit.
