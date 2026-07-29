# Browser proof — 2026-07-28

Surface: Chrome selected by the installed browser-control runtime  
URL: `http://127.0.0.1:4173/`  
Historical server command:
`python3 -m http.server 4173 --bind 127.0.0.1 --directory prototype`

The preserved proof now runs from the repository root with:

```sh
python3 -m http.server 4173 --bind 127.0.0.1 \
  --directory docs/evidence/frontend/approved-static-proof
```

## Observed desktop interaction

1. The first viewport rendered a quiet cream editorial page with the large heading “One thoughtful conversation, made visible.” Below it were two balanced cards: the empty conversation and a pale independent-quality panel. The consent and opt-out row was initially hidden after correcting a CSS `[hidden]` conflict found by visual inspection.
2. Clicking “Import CRM lead” visibly changed the lead to Maya Chen, showed her course, career-change, and evening preference, revealed the quiet consent/opt-out row, and enabled “Generate first message.”
3. Clicking “Generate first message” visibly appended a dark-green outbound bubble labelled “Sent automatically · just now”, then Maya’s warm neutral reply. The right panel changed from its empty state to a score of 84, six signal bars, a thread summary, and a plain-language explanation under the heading “Independent quality read.”
4. Two more “Generate next response” actions produced the complete six-message exchange. The conversation area scrolled to the newest messages without shifting the page. The final right panel visibly showed 93/100, updated category values, the summary “Maya has moved from initial interest to a clear, comfortable next step,” and an explanation tied to the accepted course chat. The footer visibly ended at “Conversation complete.”
5. No approval-and-send action or waiting-for-approval language appeared. Each outbound message visibly carried automatic-send language.

## Responsive and runtime observations

- At a 390 × 844 viewport, the cards stacked in one column, the primary buttons expanded to the available width, and the document reported `scrollWidth: 390` and `clientWidth: 390`, so there was no horizontal page clipping.
- The empty-state consent row was actually hidden (`factsHidden: true`).
- The browser reported no warning or error console entries.
- The desktop default viewport and phone viewport both rendered readable type, full-width touch controls, and visible separation between conversation and evaluation.

## Limitations

- Data, reply timing, messages, scores, and explanations are deterministic fixtures.
- No real agent, evaluator, Java backend, CRM, SMS, persistence, network failure, authentication, or accessibility audit was exercised.
- Visual inspection covered the main desktop flow and empty mobile layout, not an exhaustive browser matrix.
- The score presentation demonstrates frontend comprehension, not the validity of a future evaluation method.

## Source identity

The project is not version controlled. Exact proof hashes:

- `docs/evidence/frontend/approved-static-proof/index.html`: `029178e2c7148e67f21c3235e68757ff0514afa7b25a398c0d3b32756e958142`
- `docs/evidence/frontend/approved-static-proof/styles.css`: `029d33be4cf77d4a1668bc14c7773c46e52dc94eb4779131c5dbb37c136b59d2`
- `docs/evidence/frontend/approved-static-proof/app.js`: `f709536a5e65cea68d6bd58490554bad7df3e0b3bcf6e8ba5921fc9ba72929e3`

The static proof used local deterministic data only. Its executable files
contained no credential handling, external requests, approval controls, Java
source, or harness source.
