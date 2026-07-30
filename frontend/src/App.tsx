import { type FormEvent, useCallback, useEffect, useRef, useState } from "react";
import {
  conversationGateway,
  type DemoConfiguration,
  type ConversationView
} from "./lib/conversationGateway";
import "./styles.css";

const MAX_REPLY_LENGTH = 480;
const QUICK_REPLIES = [
  "Evenings would work best",
  "How long does it take?",
  "Yes, let’s book a chat"
];

export default function App() {
  const [conversation, setConversation] = useState<ConversationView | null>(null);
  const [generationProvider, setGenerationProvider] =
    useState<DemoConfiguration["generationProvider"] | null>(null);
  const [busy, setBusy] = useState(false);
  const [composing, setComposing] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [liveMessage, setLiveMessage] = useState("");
  const [replyText, setReplyText] = useState("");
  const thread = useRef<HTMLDivElement>(null);
  const importButton = useRef<HTMLButtonElement>(null);
  const replyInput = useRef<HTMLTextAreaElement>(null);
  const routeRequest = useRef(0);
  const hasSentOutbound = conversation?.messages.some(
    (message) => message.direction === "OUTBOUND" && message.deliveryStatus === "SENT"
  ) ?? false;
  const assessing = conversation?.qualityStatus === "PENDING" && hasSentOutbound;
  const quality = assessing ? null : conversation?.latestEvaluation ?? null;
  const fixtureQuality = quality?.source === "fixture-evaluator";
  const judge = quality?.judge ?? null;
  const finished = conversation?.status === "BOOKING_COMPLETE";
  const closed = conversation?.status === "CLOSED";
  const optedOut = conversation?.status === "OPTED_OUT";
  const latestMessage = conversation?.messages.at(-1) ?? null;
  const latestProposalRefused = latestMessage?.deliveryStatus === "REFUSED";
  const endState = finished || closed || optedOut || latestProposalRefused;
  const canAdvance = conversation?.status === "AWAITING_REPLY" && !busy;
  const canSendReply = canAdvance && replyText.trim().length > 0;
  const codexMode = generationProvider === "codex";
  const hasPendingReply = codexMode
    && conversation?.status === "READY_TO_SEND"
    && latestMessage?.direction === "INBOUND";
  const canResumeReply = hasPendingReply && !busy;
  const actionLabel = busy
    ? "Updating conversation…"
    : conversation
      ? "Advance Maya’s reply"
      : "Import lead to begin";

  const resetDemoState = useCallback(() => {
    setConversation(null);
    setBusy(false);
    setComposing(false);
    setError(null);
    setLiveMessage("");
    setReplyText("");
  }, []);

  useEffect(() => {
    conversationGateway.configuration()
      .then((configuration) => setGenerationProvider(configuration.generationProvider))
      .catch((cause: unknown) => setError(messageFrom(cause)));
  }, []);

  useEffect(() => {
    function syncWithUrl() {
      const request = ++routeRequest.current;
      const conversationId = new URL(window.location.href).searchParams.get("conversation");
      resetDemoState();
      if (!conversationId) return;

      setBusy(true);
      conversationGateway.load(conversationId)
        .then((view) => {
          if (routeRequest.current !== request) return;
          setConversation(view);
          setLiveMessage("The durable conversation was restored from the Java backend.");
        })
        .catch((cause: unknown) => {
          if (routeRequest.current === request) setError(messageFrom(cause));
        })
        .finally(() => {
          if (routeRequest.current === request) setBusy(false);
        });
    }

    syncWithUrl();
    window.addEventListener("popstate", syncWithUrl);
    return () => {
      routeRequest.current += 1;
      window.removeEventListener("popstate", syncWithUrl);
    };
  }, [resetDemoState]);

  useEffect(() => {
    thread.current?.scrollTo({ top: thread.current.scrollHeight, behavior: "smooth" });
  }, [conversation?.messages.length, composing]);

  useEffect(() => {
    const conversationId = conversation?.conversationId;
    if (!conversationId || !assessing) return;

    let active = true;
    let timer: number | undefined;
    const poll = async () => {
      try {
        const view = await conversationGateway.load(conversationId);
        if (!active) return;
        setConversation((current) =>
          current?.conversationId === conversationId ? view : current
        );
        if (view.qualityStatus === "PENDING") {
          timer = window.setTimeout(poll, 400);
        }
      } catch {
        if (active) timer = window.setTimeout(poll, 800);
      }
    };

    timer = window.setTimeout(poll, 250);
    return () => {
      active = false;
      if (timer !== undefined) window.clearTimeout(timer);
    };
  }, [assessing, conversation?.conversationId]);

  async function importLead() {
    setBusy(true);
    setError(null);
    try {
      const view = await conversationGateway.importMaya();
      acceptView(view);
      setLiveMessage(
        view.messages.at(-1)?.deliveryStatus === "REFUSED"
          ? "Maya was imported, but Java refused the proposed message before send."
          : "Maya was imported and the first outbound sent automatically."
      );
    } catch (cause) {
      setError(messageFrom(cause));
    } finally {
      setBusy(false);
    }
  }

  async function showRefusedProposal() {
    setBusy(true);
    setError(null);
    try {
      const view = await conversationGateway.importRefusedPriceMaya();
      acceptView(view);
      setLiveMessage("Maya was imported, but Java refused the proposed message before send.");
    } catch (cause) {
      setError(messageFrom(cause));
    } finally {
      setBusy(false);
    }
  }

  async function advanceReply() {
    if (!conversation || !canAdvance) return;
    setBusy(true);
    setError(null);
    try {
      const view = await conversationGateway.advanceMayaReply(conversation.conversationId);
      acceptView(view);
      setLiveMessage(
        view.status === "BOOKING_COMPLETE"
          ? "Maya received the booking confirmation and meeting link. The durable conversation is complete."
          : "Maya replied and Java sent the next eligible outbound automatically."
      );
    } catch (cause) {
      setError(messageFrom(cause));
    } finally {
      setBusy(false);
    }
  }

  async function sendReply(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!conversation || !canSendReply) return;

    const submittedReply = replyText;
    setBusy(true);
    setError(null);
    try {
      const recorded = await conversationGateway.recordMayaReply(
        conversation.conversationId,
        submittedReply
      );
      acceptView(recorded);
      setReplyText("");
      setLiveMessage("Maya’s reply was recorded.");

      if (recorded.status === "OPTED_OUT") {
        setLiveMessage("Maya opted out. No further message can send.");
        return;
      }

      await processRecordedReply(recorded.conversationId);
    } catch (cause) {
      await reconcileAfterProcessFailure(conversation.conversationId, cause);
    } finally {
      setComposing(false);
      setBusy(false);
    }
  }

  async function resumeReply() {
    if (!conversation || !canResumeReply) return;
    setBusy(true);
    setError(null);
    try {
      await processRecordedReply(conversation.conversationId);
    } catch (cause) {
      await reconcileAfterProcessFailure(conversation.conversationId, cause);
    } finally {
      setComposing(false);
      setBusy(false);
    }
  }

  async function processRecordedReply(conversationId: string) {
    setComposing(true);
    const view = await conversationGateway.processNextAction(conversationId);
    acceptView(view);
    setLiveMessage(
      view.messages.at(-1)?.deliveryStatus === "REFUSED"
        ? "Maya’s reply remains recorded, but Java refused the proposed response before send."
        : "Maya’s reply remains recorded and Enrola sent its response."
    );
  }

  async function reconcileAfterProcessFailure(conversationId: string, cause: unknown) {
    try {
      acceptView(await conversationGateway.load(conversationId));
    } catch {
      // Keep the last confirmed projection when reconciliation is unavailable.
    }
    setError(messageFrom(cause));
  }

  function chooseQuickReply(text: string) {
    setReplyText(text);
    window.requestAnimationFrame(() => replyInput.current?.focus());
  }

  function acceptView(view: ConversationView) {
    setConversation(view);
    const url = new URL(window.location.href);
    url.searchParams.set("conversation", view.conversationId);
    window.history.replaceState(null, "", url);
  }

  function startNewDemo() {
    routeRequest.current += 1;
    const url = new URL(window.location.href);
    url.searchParams.delete("conversation");
    url.hash = "";
    window.history.pushState(null, "", url);
    resetDemoState();
    setLiveMessage("The start screen is ready for a fresh demo.");
    window.requestAnimationFrame(() => importButton.current?.focus());
  }

  const nextAction = !conversation
    ? "Importing the eligible lead sends the first outbound immediately."
    : optedOut
      ? "Maya opted out. No further message can send."
      : closed
        ? "Enrola reached its conversation limit and closed the exchange gracefully. No further message can send."
        : finished
          ? "Maya’s course chat is confirmed, with a clear meeting link in the final message."
          : latestProposalRefused
            ? "Java refused the proposal before send. The conversation is still eligible, but generation must be corrected before processing again."
            : hasPendingReply
              ? "Maya’s reply is safely recorded. Enrola still needs to compose its response."
              : codexMode
                ? "Write Maya’s next reply. It will appear here before Enrola begins composing."
                : "Maya’s next fixture reply enters at the provider boundary; Java decides what follows.";

  return (
    <main className="shell">
      <header className="masthead">
        <a className="wordmark" href="#top" aria-label="Enrola demo home">enrola</a>
        <div className="masthead-actions">
          <span className="proof-label">Conversation demo</span>
          {conversation && (
            <button className="new-demo-small" type="button" onClick={startNewDemo} disabled={busy}>
              Start a new demo
            </button>
          )}
        </div>
      </header>

      <section id="top" className="intro" aria-labelledby="page-title">
        <p className="eyebrow">A warmer path from interest to enrolment</p>
        <h1 id="page-title">One thoughtful conversation,<br />made visible.</h1>
        <p>Import a lead, let the conversation progress naturally, and see a post-send quality read alongside every response.</p>
      </section>

      {error && <p className="request-error" role="alert">{error}</p>}

      <section className="workspace" aria-label="Lead conversation workspace">
        <article className="conversation-card">
          <header className="lead-header">
            <div>
              <p className="section-label">Conversation</p>
              <h2>{conversation?.lead.name ?? "No lead imported"}</h2>
              <p>{conversation ? leadDetail(conversation) : "A single mocked CRM record is ready."}</p>
            </div>
            <div className="lead-actions">
              <button ref={importButton} className="primary" type="button" onClick={importLead} disabled={conversation !== null || busy}>
                {conversation ? "Lead imported" : busy ? "Importing…" : "Import CRM lead"}
              </button>
              {!conversation && (
                <button className="secondary" type="button" onClick={showRefusedProposal} disabled={busy}>
                  Show refused proposal
                </button>
              )}
            </div>
          </header>

          {conversation && (
            <div className={`facts ${optedOut || closed ? "opted-out" : ""}`} aria-label="Conversation policy facts">
              <span><i aria-hidden="true" />{closed ? "Conversation closed" : conversation.consent.active ? "Active consent" : "Opted out"}</span>
              <span>{closed || !conversation.consent.active ? "No further messages will send" : "Reply STOP to opt out"}</span>
            </div>
          )}

          <div className="thread" ref={thread} aria-live="polite">
            {!conversation ? (
              <div className="empty-state"><span>01</span><p>Import Maya’s mocked lead record to begin.</p></div>
            ) : conversation.messages.map((message) => (
              <article
                className={`message ${
                  message.deliveryStatus === "REFUSED"
                    ? "refused"
                    : message.direction === "OUTBOUND"
                      ? "outbound"
                      : "inbound"
                }`}
                key={message.id}
              >
                <p>{message.body}</p>
                {message.deliveryStatus === "REFUSED" && (
                  <div className="refusal" role="alert">
                    <strong>Message refused before send</strong>
                    <span>No message was sent. Java recorded why:</span>
                    <ul>
                      {message.refusalReasons.map((failure) => (
                        <li key={`${message.id}-${failure.code}`}>{failure.detail}</li>
                      ))}
                    </ul>
                  </div>
                )}
                <small>
                  {message.deliveryStatus === "REFUSED"
                    ? "Not sent · Java hard rule"
                    : message.direction === "OUTBOUND"
                      ? "Sent automatically"
                      : "Maya"}
                </small>
              </article>
            ))}
            {composing && (
              <article className="message outbound typing-indicator" aria-label="Enrola is typing">
                <p aria-hidden="true"><i /><i /><i /></p>
                <small>Enrola is typing…</small>
              </article>
            )}
          </div>

          <footer className="composer">
            {endState ? (
              <>
                <p>{nextAction}</p>
                <button className="primary" type="button" onClick={startNewDemo} disabled={busy}>
                  Start a new demo
                </button>
              </>
            ) : generationProvider === null ? (
              <p>Loading the reply mode…</p>
            ) : codexMode ? (
              <>
                <p>{nextAction}</p>
                {conversation?.status === "AWAITING_REPLY" && (
                  <form className="reply-form" onSubmit={sendReply}>
                    <div className="quick-replies" aria-label="Quick replies">
                      {QUICK_REPLIES.map((reply) => (
                        <button
                          type="button"
                          className="quick-reply"
                          onClick={() => chooseQuickReply(reply)}
                          disabled={busy}
                          key={reply}
                        >
                          {reply}
                        </button>
                      ))}
                    </div>
                    <label htmlFor="maya-reply">Reply as Maya</label>
                    <div className="reply-row">
                      <textarea
                        id="maya-reply"
                        ref={replyInput}
                        value={replyText}
                        onChange={(event) => setReplyText(event.target.value)}
                        maxLength={MAX_REPLY_LENGTH}
                        rows={2}
                        disabled={busy}
                        placeholder="Type what Maya says next…"
                      />
                      <button className="primary" type="submit" disabled={!canSendReply}>
                        Send reply
                      </button>
                    </div>
                    <small>{replyText.length} / {MAX_REPLY_LENGTH}</small>
                  </form>
                )}
                {conversation?.status === "READY_TO_SEND"
                  && latestMessage?.direction === "INBOUND" && (
                    <button
                      className="primary"
                      type="button"
                      onClick={resumeReply}
                      disabled={!canResumeReply}
                    >
                      Try Enrola’s response again
                    </button>
                  )}
              </>
            ) : (
              <>
                <p>{nextAction}</p>
                <button className="primary" type="button" onClick={advanceReply} disabled={!canAdvance}>
                  {actionLabel}
                </button>
              </>
            )}
          </footer>
        </article>

        <aside className="quality-card" aria-labelledby="quality-title">
          <header>
            <p className="section-label">
              {!quality
                ? "Post-send quality"
                : fixtureQuality
                  ? "Fixture quality example"
                  : "Independent quality read"}
            </p>
            <h2 id="quality-title">How the conversation is landing</h2>
            <p>
              {!quality
                ? "The latest sent message will be assessed without changing delivery."
                : fixtureQuality
                ? "Account-free canned scores for the public demo; no message analysis is claimed."
                : "Same model · separate judge prompt · post-send only"}
            </p>
          </header>
          {!quality ? (
            <div className="quality-empty" role="status" aria-live="polite">
              <div className="pulse" aria-hidden="true" />
              <p>
                {assessing
                  ? "Assessing… The latest message is already sent. No score exists until this post-send read finishes."
                  : conversation?.qualityStatus === "UNAVAILABLE"
                  ? "Deterministic assessment is unavailable for the latest turn. No score was created; the sent conversation remains authoritative."
                  : "Quality signals will appear after the first outbound message."}
              </p>
            </div>
          ) : (
            <div className="quality-content">
              {conversation?.qualityStatus === "UNAVAILABLE" && (
                <p className="quality-warning">The latest assessment is unavailable; this is the last valid snapshot.</p>
              )}
              {conversation?.qualityStatus === "PARTIAL" && (
                <p className="quality-warning">Judge unavailable. Deterministic guardrail findings are retained; no score was created.</p>
              )}
              <section className="assessment-axes" aria-label="Quality assessment axes">
                <div className={`guardrail-panel verdict-${quality.guardrailVerdict.toLowerCase()}`}>
                  <p className="section-label">Deterministic guardrails</p>
                  <strong>{guardrailLabel(quality.guardrailVerdict)}</strong>
                  {quality.guardrails.length === 0 ? (
                    <p>No real guardrail check ran for this fixture.</p>
                  ) : (
                    <ul>
                      {quality.guardrails.map((finding) => (
                        <li className={`finding-${finding.status.toLowerCase()}`} key={finding.code}>
                          <span>{guardrailName(finding.code)}</span>
                          <small>{finding.status} · {finding.detail}</small>
                        </li>
                      ))}
                    </ul>
                  )}
                </div>
                <div className="judge-panel">
                  {judge ? (
                    <section className="summary">
                      <div className="score-ring" aria-label={`Overall quality score ${judge.score} out of 100`}>
                        <strong>{judge.score}</strong><span>/ 100</span>
                      </div>
                      <div><p className="section-label">Judge summary</p><p>{judge.summary}</p></div>
                    </section>
                  ) : (
                    <div className="judge-unavailable">
                      <p className="section-label">Qualitative judge</p>
                      <strong>Unavailable</strong>
                      <p>No qualitative score, summary, explanation, or signals were invented.</p>
                    </div>
                  )}
                </div>
              </section>
              {judge && (
                <>
                  <div className="signals">
                    {judge.signals.map((signal) => (
                      <div className="signal" key={signal.name}>
                        <span>{signal.name}</span>
                        <div className="signal-track"><i style={{ width: `${signal.score}%` }} /></div>
                        <strong>{signal.score}</strong>
                      </div>
                    ))}
                  </div>
                  <section className="explanation">
                    <p className="section-label">Judge observations</p><p>{judge.explanation}</p>
                  </section>
                </>
              )}
              <details className="provenance">
                <summary>Evaluation provenance</summary>
                <p>{quality.source}</p>
                <code>{quality.evaluatorVersion}</code>
                {!fixtureQuality && (
                  <p>A fresh judge task reads the finished artifact without generator drafts or reasoning. It shares the model, account, and transport and has no send authority.</p>
                )}
              </details>
            </div>
          )}
        </aside>
      </section>
      <p className="sr-only" aria-live="polite">{liveMessage}</p>
    </main>
  );
}

function leadDetail(conversation: ConversationView) {
  const { course, situation, studyPreference } = conversation.lead;
  return `${course} · ${situation} · ${studyPreference}`;
}

function messageFrom(cause: unknown) {
  return cause instanceof Error ? cause.message : "The conversation could not be updated.";
}

function guardrailLabel(verdict: ConversationView["evaluations"][number]["guardrailVerdict"]) {
  return {
    PASS: "Pass",
    REVIEW: "Review",
    FAIL: "Fail",
    NOT_APPLICABLE: "Not run"
  }[verdict];
}

function guardrailName(code: ConversationView["evaluations"][number]["guardrails"][number]["code"]) {
  return {
    UNSUPPORTED_CONCRETE_CLAIM: "Concrete claims",
    OPT_OUT_AFFORDANCE: "Opt-out wording",
    CHANNEL_SHAPE: "SMS shape",
    PLACEHOLDER_RESIDUE: "Template residue",
    SINGLE_NEXT_STEP: "Single next step"
  }[code];
}
