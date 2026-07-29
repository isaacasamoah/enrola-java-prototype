# Frontend Build verification — 2026-07-28

## Migration contract

Verdict: **TRANSITION**. The approved static prototype was replaced as the runnable surface by the local Vite + React + TypeScript application.

- Added: project runtime, typed scenario data, explicit session transition module, component test, React presentation, README.
- Modified: project entry point and local run instructions.
- Deleted from runtime: the original static `index.html`, `styles.css`, and
  `app.js`.
- Preserved evidence: those assets now live in
  `docs/evidence/frontend/approved-static-proof/`; they are not referenced by
  the application or package scripts.

## Commands and observations

| Command | Observed outcome |
| --- | --- |
| `git init -b main` | Local repository initialized; no remote configured. |
| `cd frontend && npm install` | Dependencies installed with no reported vulnerabilities. |
| `cd frontend && npm run check` | Type check, production build, and deterministic session tests pass. |
| `cd frontend && npm run dev -- --port 4175` | Local Vite server serves the demo only on loopback. |
| `cd frontend && npm run test:browser` | Chrome completed the interaction at 1440 × 960 and 390 × 844: import, three automatic sends, three replies, quality updates, keyboard-visible focus, no horizontal overflow, no browser errors, and the final course-chat next step. |
| Source residue scan | The runtime contained no credential or external-model integration and exposed no approval path. |

## Limits retained for Test Gate

The demo is fully mocked and deterministic. It demonstrates frontend comprehension and layout, not a real agent, evaluator methodology, CRM/SMS connectivity, Java/Spring Boot, model integration, network failure behavior, authentication, persistence, payment, or a full accessibility audit.
