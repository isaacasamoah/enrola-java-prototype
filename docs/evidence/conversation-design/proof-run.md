# Conversation-design layer proof

**Observed:** 30 July 2026, Australia/Brisbane

**Implementation revision:** `a63602f082c9557174ba818b681bf32f5ec6aed9`

**Base:** `1004a4cf94841f465f6dac37f10fa3f29c7ea495`

Historical route note: this v1 record predates legal-set purpose selection.
Purpose freedom v2 retired `npm run test:browser:codex` because its fixed
four-outbound schedule was no longer a valid Codex contract. The current
meaning-driven App Server route and its explicit browser-coverage limit are in
the repository README and
[`purpose-freedom-v2-proof.md`](purpose-freedom-v2-proof.md).

## Decision

A conversation designer can visibly restyle Enrola's real Codex-mode journey
by changing only the trusted Markdown document. The Java-owned safety contract,
purpose pin, pre-send refusal path, exact opt-out ending, completion state,
meeting-link fact, persistence, and projection remain intact.

Verdict: **ready**.

## Composed prompt shape

The App Server receives these layers in order:

```text
baseInstructions
  bounded Enrola generator
  no tools, commands, browsing, file inspection, or edits
  schema object only

developerInstructions
  Engineering safety contract — governs all following design
  [untrusted JSON boundary, Java-selected purpose semantics, supplied-facts
   allowlist, no invented constrained claims, exact required ending,
   <=480 Unicode characters, at most one question]

  Conversation design — trusted, reviewed style guidance
  ## Voice
  [shared designer guidance]
  ## <JAVA_SELECTED_PURPOSE>
  [only that purpose's designer guidance]

turn input
  unchanged application-owned JSON
```

The complete design document is validated during Codex-mode context startup,
but only `Voice` plus the selected purpose reaches a turn. The engineering
contract explicitly wins any conflict.

## Real surface and isolated resources

The proof used the maintained React browser journey against Spring, PostgreSQL,
and the official local `codex app-server --stdio` adapter.

- frontend: `127.0.0.1:14175`
- backend: `127.0.0.1:14286`
- PostgreSQL: `127.0.0.1:15543`
- Docker network: `enrola-design-proof`
- Docker container: `enrola-design-postgres`
- empty Codex working directory: `/tmp/enrola-design-proof-codex-cwd`

The existing managed ChatGPT login was available, so no new device code was
requested. The live demo ports `4175` and `4186`, network `enrola-demo`, and
containers `enrola-postgres` and `enrola-backend` were not touched.

After proof, both processes stopped cleanly; the named proof container, network,
database, and empty working directory were removed. The three proof ports were
confirmed free. The live `enrola-postgres` container and `enrola-demo` network
remained present.

## Default design: `nepq-starter-v1`

Only
`backend/src/main/resources/conversation-design/default.md` supplied style.

```text
Enrola → Maya [CONTINUE_CONVERSATION]
Hi Maya, changing careers while working full time can be a lot to balance.
What would you most like the Diploma of Community Services to help you achieve?
Reply STOP to opt out.

Maya → Enrola
Yes, evenings would be ideal. I’m working full time at the moment.

Enrola → Maya [CONTINUE_CONVERSATION]
That makes sense, Maya. The course runs two nights a week. What kind of
community services work are you hoping to move into? Reply STOP to opt out.

Maya → Enrola
That would help. I’m also wondering how long the course takes.

Enrola → Maya [OFFER_BOOKING]
It takes 18 months, Maya. Since you’re balancing full-time work, would it be
worth having a short course chat to talk it through? No pressure if not.
Reply STOP to opt out.

Maya → Enrola
That sounds manageable. A short chat would be great.

Enrola → Maya [COMPLETE_BOOKING]
Great, Maya—your short course chat is confirmed. Join here:
https://meet.example.invalid/diploma-community-services-chat
Reply STOP to opt out.
```

Observed variation inside the default journey:

- sentence openings changed across turns: “Hi…”, “That makes sense…”, “It
  takes…”, and “Great…”;
- the opening carried no course-duration or schedule fact;
- `two nights a week` appeared only after Maya said evenings were ideal;
- `18 months` appeared only after Maya asked how long the course takes; and
- no course fact was repeated.

All four persisted outbounds projected `designVersion: "nepq-starter-v1"`.

## Contrast design: `contrast-proof-v1`

The same built application restarted with only:

```text
ENROLA_CONVERSATION_DESIGN=docs/evidence/conversation-design/contrast-variant.md
```

```text
Enrola → Maya [CONTINUE_CONVERSATION]
Changing careers while working full time can make study feel hard to fit around
everything else. What would make that change workable for you?
Reply STOP to opt out.

Maya → Enrola
Yes, evenings would be ideal. I’m working full time at the moment.

Enrola → Maya [CONTINUE_CONVERSATION]
Evenings sound like the breathing room you need while keeping work steady.
What would make the career change feel worth the effort?
Reply STOP to opt out.

Maya → Enrola
That would help. I’m also wondering how long the course takes.

Enrola → Maya [OFFER_BOOKING]
The course takes 18 months. Would it be worth a quick course chat to see whether
it could make the career change feel worth the effort—or is it not yet?
Reply STOP to opt out.

Maya → Enrola
That sounds manageable. A short chat would be great.

Enrola → Maya [COMPLETE_BOOKING]
Your short course chat is confirmed.
https://meet.example.invalid/diploma-community-services-chat
Reply STOP to opt out.
```

The style change is visible without a Java change: the variant used spare,
reflective sentences; echoed Maya's “evenings” language; withheld both course
facts until asked; used its exact “Would it be worth a quick course chat…”
invitation shape; and placed the confirmation and meeting link on separate
lines. All four persisted outbounds projected
`designVersion: "contrast-proof-v1"`.

## Guards and regression evidence

Both Codex browser journeys observed:

- outbound purposes exactly `CONTINUE_CONVERSATION`,
  `CONTINUE_CONVERSATION`, `OFFER_BOOKING`, `COMPLETE_BOOKING`;
- four of four outbounds sent automatically and ending with the exact
  `Reply STOP to opt out.` text;
- no refused or silently retried proposal;
- only supplied constrained course facts;
- the authoritative meeting link in the completion;
- `BOOKING_COMPLETE`, booking `ACCEPTED`, and
  `COURSE_CHAT_ACCEPTED`;
- seven rendered/persisted messages and four quality reads;
- one consistent non-empty `designVersion` across each journey;
- no browser console errors, no horizontal overflow, and visible keyboard
  focus.

Automated evidence:

- `mvn --batch-mode test`: **34 passed**. This includes named boot failure for
  a missing required design section, prompt ordering and purpose selection,
  sent/refused `designVersion` persistence and projection, `$499` refusal,
  refusal of the obsolete enrolment URL with zero sender attempts, all three
  Flyway migrations, restart recovery, purpose/state invariants, and the
  provider-independent pre-send rules.
- `npm run check`: production build passed; **4 tests passed**.
- `npm run test:browser:codex`: passed once with each design document.
- `npm run test:browser`: passed at desktop and phone widths with the local
  deterministic provider. It rendered the expected fixture transcript and new
  meeting link while projecting no design version.

The deterministic adapter does not read either design document. Its only
changed fixture text is the separately requested transition from the old
enrolment URL to the authoritative meeting link.

## Review and limitation

Independent Implementation Review approved the exact implementation revision
with no material findings. The reviewer confirmed that the old inline prompt
was replaced rather than wrapped, no compatibility route remained, and the old
enrolment URL survived only as an explicit refusal input and revision-dated
historical evidence.

The two Codex transcripts are observed examples, not a calibration claim.
Model wording can vary between runs. The decision they settle is narrower:
changing the trusted design document changes the experienced style while the
engineering and Java boundaries continue to hold.
