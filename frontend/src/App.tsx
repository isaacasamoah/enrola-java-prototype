import { useEffect, useMemo, useRef, useState } from "react";
import {
  conversationGateway,
  type ConversationView
} from "./lib/conversationGateway";
import "./styles.css";

export default function App() {
  const [conversation, setConversation] = useState<ConversationView | null>(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [liveMessage, setLiveMessage] = useState("");
  const thread = useRef<HTMLDivElement>(null);
  const quality = conversation?.latestEvaluation ?? null;
  const finished = conversation?.status === "BOOKING_COMPLETE";
  const optedOut = conversation?.status === "OPTED_OUT";
  const latestMessage = conversation?.messages.at(-1) ?? null;
  const latestProposalRefused = latestMessage?.deliveryStatus === "REFUSED";
  const canAdvance = conversation?.status === "AWAITING_REPLY" && !busy;

  useEffect(() => {
    const conversationId = new URL(window.location.href).searchParams.get("conversation");
    if (!conversationId) return;
    setBusy(true);
    conversationGateway.load(conversationId)
      .then((view) => {
        setConversation(view);
        setLiveMessage("The durable conversation was restored from the Java backend.");
      })
      .catch((cause: unknown) => setError(messageFrom(cause)))
      .finally(() => setBusy(false));
  }, []);

  useEffect(() => {
    thread.current?.scrollTo({ top: thread.current.scrollHeight, behavior: "smooth" });
  }, [conversation?.messages.length]);

  const actionLabel = useMemo(() => {
    if (busy) return "Updating conversation…";
    if (!conversation) return "Import lead to begin";
    if (finished) return "Conversation complete";
    if (optedOut) return "Lead opted out";
    if (latestProposalRefused) return "Message refused";
    return "Advance Maya’s reply";
  }, [busy, conversation, finished, optedOut, latestProposalRefused]);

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
          ? "Maya received the booking confirmation and enrolment link. The durable conversation is complete."
          : "Maya replied and Java sent the next eligible outbound automatically."
      );
    } catch (cause) {
      setError(messageFrom(cause));
    } finally {
      setBusy(false);
    }
  }

  function acceptView(view: ConversationView) {
    setConversation(view);
    const url = new URL(window.location.href);
    url.searchParams.set("conversation", view.conversationId);
    window.history.replaceState(null, "", url);
  }

  const nextAction = !conversation
    ? "Importing the eligible lead sends the first outbound immediately."
    : optedOut
      ? "Maya opted out. No further message can send."
      : finished
        ? "Maya’s course chat is confirmed, with a clear enrolment link in the final message."
        : latestProposalRefused
          ? "Java refused the proposal before send. The conversation is still eligible, but generation must be corrected before processing again."
        : "Maya’s next fixture reply enters at the provider boundary; Java decides what follows.";

  return (
    <main className="shell">
      <header className="masthead">
        <a className="wordmark" href="#top" aria-label="Enrola demo home">enrola</a>
        <span className="proof-label">Conversation demo</span>
      </header>

      <section id="top" className="intro" aria-labelledby="page-title">
        <p className="eyebrow">A warmer path from interest to enrolment</p>
        <h1 id="page-title">One thoughtful conversation,<br />made visible.</h1>
        <p>Import a lead, let the conversation progress naturally, and see an independent quality read alongside every response.</p>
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
              <button className="primary" type="button" onClick={importLead} disabled={conversation !== null || busy}>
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
            <div className={`facts ${optedOut ? "opted-out" : ""}`} aria-label="Conversation policy facts">
              <span><i aria-hidden="true" />{conversation.consent.active ? "Active consent" : "Opted out"}</span>
              <span>{conversation.consent.active ? "Reply STOP to opt out" : "No further messages will send"}</span>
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
          </div>

          <footer className="composer">
            <p>{nextAction}</p>
            <button className="primary" type="button" onClick={advanceReply} disabled={!canAdvance}>
              {actionLabel}
            </button>
          </footer>
        </article>

        <aside className="quality-card" aria-labelledby="quality-title">
          <header>
            <p className="section-label">Independent quality read</p>
            <h2 id="quality-title">How the conversation is landing</h2>
            <p>Deterministic assessment, kept separate from message generation.</p>
          </header>
          {!quality ? (
            <div className="quality-empty">
              <div className="pulse" aria-hidden="true" />
              <p>
                {conversation?.qualityStatus === "UNAVAILABLE"
                  ? "Quality is unavailable for the latest turn. The sent conversation remains authoritative."
                  : "Quality signals will appear after the first outbound message."}
              </p>
            </div>
          ) : (
            <div className="quality-content">
              {conversation?.qualityStatus === "UNAVAILABLE" && (
                <p className="quality-warning">The latest quality read is unavailable; this is the last valid independent snapshot.</p>
              )}
              <section className="summary">
                <div className="score-ring" aria-label={`Overall quality score ${quality.score} out of 100`}>
                  <strong>{quality.score}</strong><span>/ 100</span>
                </div>
                <div><p className="section-label">Thread summary</p><p>{quality.summary}</p></div>
              </section>
              <div className="signals">
                {quality.signals.map((signal) => (
                  <div className="signal" key={signal.name}>
                    <span>{signal.name}</span>
                    <div className="signal-track"><i style={{ width: `${signal.score}%` }} /></div>
                    <strong>{signal.score}</strong>
                  </div>
                ))}
              </div>
              <section className="explanation">
                <p className="section-label">Why this reads well</p><p>{quality.explanation}</p>
              </section>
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
