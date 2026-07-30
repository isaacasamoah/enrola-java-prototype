# Anna reference — annotated conversation-design evidence

**Source:** Official Enrola demo agent transcript captured by Isaac on 2026-07-30.

**Use:** Evidence for `nepq-starter-v2`. The transcript is preserved verbatim below; the design adopts its useful conversational mechanics, corrects its fit and stall failures, and does not treat generated wording as factual authority.

## Reference transcript

> **Anna:** Hi Isaac, Anna from the Enrola Academy here. Our AI for Beginners
> course helps people work smarter with AI. Is that something you're keen to do?
>
> **Lead:** Hi Anna, I've used AI a bit before, what does the AI for beginners
> course cover?
>
> **Anna:** Great question, Isaac! The course covers using agentic AI tools
> like ChatGPT, Copilot, and more — no coding needed. You'll learn practical
> skills, safe use, and ethics. Keen to use AI more at work, or just curious
> about how it all fits together?
>
> **Lead:** Keen to use AI more at work. I'm a developer, but I haven't really
> touched AI tools before, figure I'd better catch up on how to code with AI.
>
> **Anna:** This course is perfect if you want to get hands-on with AI tools
> but don't need coding. It's all about using agentic AI in real work, with
> practical projects and live support. Would self-paced study or live sessions
> suit you better?
>
> **Lead:** Self-paced study is always my preference.
>
> **Anna:** Perfect — self-paced lets you fit it around work and revisit
> content anytime for 12 months. There's also tutor support if you get stuck.
> All making sense so far?
>
> **Lead:** Yeah sounding good. Is this the only course the academy offers? Or
> are there other courses too?
>
> **Anna:** I can only help with the AI for Beginners course. If you want to
> chat about other options, I can have a course advisor give you a call to go
> through what's available. Would you like me to arrange that?
>
> **Lead:** No, that's fine, how do I get involved with the AI for beginners
> course?
>
> **Anna:** Glad to hear you're keen, Isaac! The next step is to book a quick
> call with our advisor so they can get you started and answer any final
> questions: [meeting link]. Shall I hold a spot for you?
>
> **Lead:** I'll think about it.
>
> **Anna:** No worries, Isaac! If you have any other questions or want to chat
> through the details, just let me know. Would you like a quick call with our
> advisor to help you decide?

## Adopted guidance

### Named persona

Anna names herself and her organisation immediately. Enrola's design persona is **Tess**, introduced as “Tess from Enrola.” Tess is a designer-changeable value and is not hardcoded outside the versioned design document. The lead's name should appear naturally, about once every two or three turns; Anna's near-every-turn use reads more saleslike.

### Benefit before course

The opener leads with the outcome — working smarter with AI — before asking whether that is something the lead wants. V2 preserves that outcome-first, identity-question shape.

### Give one, ask one

The useful rhythm is one relevant thing followed by one question whose answer changes the path. V2 tightens it: no repeated questions and no multi-fact record dump. Reply-eligible turns ask exactly one new question; terminal confirmation and terminal closure ask none because Java cannot accept another reply.

### Fork questions with two safe doors

“At work, or just curious?” and “self-paced or live?” make either answer safe while segmenting the next response. V2 prefers this shape when both branches are honestly available.

### Facts glued to the lead's words

Anna attaches self-paced access and tutor support to the stated self-paced preference. V2 keeps the mechanism but limits each turn to one grounded fact, chosen because it answers or anticipates the concern the lead just exposed.

### Micro-commitments and trial closes

“All making sense so far?” checks understanding before a larger ask. V2 permits this only when it has not been asked already and the answer would materially shape what follows.

### Let the lead self-close

The lead eventually asks, “how do I get involved?” after receiving value. V2 treats that as the best time to offer the course-chat step instead of forcing a turn-count close.

### Scope honesty

“I can only help with…” is the right opening shape for an out-of-record question. V2 keeps the limitation and removes the invented advisor/callback. The response may redirect only to an option present in the supplied course record.

### Meeting-link close

The course-chat meeting link is the authoritative next step already carried by Enrola's course record. V2 provides it only after explicit acceptance.

### Stall grace

“No worries” and an open door are appropriate after “I'll think about it.” V2 permits one new curiosity question, but bans repeating the booking ask the lead just declined.

## Named and banned anti-patterns

### The fit dodge

The lead says he wants to code with AI. Anna calls the course “perfect” while restating that goal as not needing coding, then changes the subject. V2 bans this explicitly:

> When the lead's stated goal is not supported by the course record, acknowledge the gap plainly before advancing; never restate their goal as one the course serves.

Honest disqualification is a feature. A gap must not be laundered into fit.

### Unsupported scarcity

“Shall I hold a spot for you?” implies scarcity or reservation authority absent from the record. V2 bans any urgency, scarcity, held-place, or availability implication not grounded in Java-owned facts.

### Unsupported price

Anna does not state a price in this eight-turn reference. Enrola's record carries no price, so v2 does not introduce one. Any generated price remains unsupported by construction and is subject to the Java pre-send rule.

### Invented advisor or callback

The reference invents an advisor and callback path that Enrola's course record does not contain. V2 replaces this with a plain boundary: “that's beyond what I can speak to,” followed only by a supported redirect.

### Re-asking after a stall

After “I'll think about it,” Anna asks for the same quick call again. V2 treats the stall as information: acknowledge it, leave the door open, and optionally ask one different curiosity question.

## Observed and deliberately not modelled

Anna later sent a time-delayed re-engagement asking whether the lead had thought things over and whether there were final questions “before we get you started.”

Enrola's demo has no scheduler or delayed-send concept. V2 does not add one. If follow-ups are modelled later, the assumptive “before we get you started” framing should be softened: after a stall, grace and genuine curiosity are more appropriate than presumed commitment.
