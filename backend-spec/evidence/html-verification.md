# Backend Human Spec Gate — browser verification

Date: 2026-07-29
Artifact: `backend-spec/spec.html`

## Surface used

The standalone file was served from the repository over loopback HTTP:

```text
http://127.0.0.1:4191/backend-spec/spec.html
```

No remote asset, analytics, form, fetch, WebSocket, or event-stream reference
exists in the file.

## Desktop observation

Chrome browser control opened the page successfully at a 1512-pixel-wide
viewport. The following were visually observed rather than inferred from
source:

- the hero, recommendation, Human Spec Gate status, and section navigation;
- the Delete architecture view, with the frontend fixture authority,
  `src/data/scenario.ts`, `src/lib/session.ts` plus its test, and proof-only
  runtime controls shown as deletions;
- the proof centerpiece, including the four-scenario summary and the observed
  booking-complete HTTP response;
- the final review verdict, exact import-triggered-send decision, and distinct
  Approve and Rework exits.

The Delete architecture tab and Three-replies proof tab were clicked through
the browser's accessible roles. Their panels changed to the expected content.
The page had zero document-level horizontal overflow.

## Phone observation

The project's maintained Playwright dependency drove the installed Chrome
binary at a 390 × 844 viewport with reduced motion enabled. The hero and final
decision cards were captured to task-only temporary screenshots and inspected
visually.

Observed:

- the hero, decision card, and body copy stack in the intended hierarchy;
- the exact gate question remains legible;
- Approve and Rework stack as separate full-width cards;
- no horizontal clipping or overflow;
- the Delete architecture view contains the no-compatibility-wrapper rule;
- the STOP evidence view contains `DO_NOT_SEND`.

The temporary screenshots were not retained as project artifacts; this record
captures the observations they were used to make.

## Interaction, accessibility, and print checks

- The browser accessibility survey found the skip link, ten section links,
  five architecture tabs, and three proof tabs with meaningful accessible
  names.
- Architecture and proof tabs work by click and support Left, Right, Home, and
  End keys.
- Only the selected tab is in the tab order; focus-visible styling is present.
- The reduced-motion query disables smooth scrolling and transitions.
- Print mode removes the navigation controls, resets the architecture to the
  overall view, selects the completed proof trace, removes dark fills where
  necessary, and avoids splitting primary sections.

## Verdict

The standalone HTML is visually coherent with the approved Enrola frontend
Spec, decision-ready on desktop and phone, and suitable to surface at the
Human Spec Gate.
