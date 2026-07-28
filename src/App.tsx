import { useMemo, useRef, useState } from "react";
import { lead, stages } from "./data/scenario";
import { canGenerate, currentStage, initialSession, transition } from "./lib/session";
import "./styles.css";

type Message = { kind: "outbound" | "inbound"; copy: string; meta: string };

export default function App() {
  const [session, setSession] = useState(initialSession);
  const [messages, setMessages] = useState<Message[]>([]);
  const [liveMessage, setLiveMessage] = useState("");
  const replyTimer = useRef<number | undefined>(undefined);
  const quality = currentStage(session);
  const finished = session.completedStages === stages.length && !session.isWaitingForReply;
  const actionEnabled = canGenerate(session);

  const actionLabel = useMemo(() => {
    if (!session.imported) return "Generate first message";
    if (session.isWaitingForReply) return "Waiting for Maya…";
    if (finished) return "Conversation complete";
    return session.completedStages === 0 ? "Generate first message" : "Generate next response";
  }, [finished, session.completedStages, session.imported, session.isWaitingForReply]);

  function importLead() {
    setSession((value) => transition(value, "imported"));
    setLiveMessage("Maya Chen’s mocked CRM lead was imported. The first message is ready to generate.");
  }

  function generateNext() {
    const next = stages[session.completedStages];
    if (!next || !actionEnabled) return;
    setMessages((value) => [...value, { kind: "outbound", copy: next.outbound, meta: "Sent automatically · just now" }]);
    setSession((value) => transition(value, "outboundGenerated"));
    setLiveMessage("The outbound message sent automatically. The independent quality read has updated.");
    replyTimer.current = window.setTimeout(() => {
      setMessages((value) => [...value, { kind: "inbound", copy: next.inbound, meta: "Maya · just now" }]);
      setSession((value) => transition(value, "leadReplied"));
      setLiveMessage("Maya replied. The next automatic response is ready.");
    }, 450);
  }

  const nextAction = !session.imported
    ? "Nothing sends until a lead is imported."
    : session.isWaitingForReply
      ? "Quality updated independently from generation."
      : finished
        ? "Maya is ready for a short course chat."
        : session.completedStages === 0
          ? "The outbound message will send automatically."
          : "Maya replied. The next response will send automatically.";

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

      <section className="workspace" aria-label="Lead conversation workspace">
        <article className="conversation-card">
          <header className="lead-header">
            <div>
              <p className="section-label">Conversation</p>
              <h2>{session.imported ? lead.name : "No lead imported"}</h2>
              <p>{session.imported ? lead.detail : "A single mocked CRM record is ready."}</p>
            </div>
            <button className="primary" type="button" onClick={importLead} disabled={session.imported}> 
              {session.imported ? "Lead imported" : "Import CRM lead"}
            </button>
          </header>

          {session.imported && <div className="facts" aria-label="Conversation policy facts"><span><i aria-hidden="true" />Active consent</span><span>Reply STOP to opt out</span></div>}

          <div className="thread" aria-live="polite">
            {!session.imported ? <div className="empty-state"><span>01</span><p>Import Maya’s mocked lead record to begin.</p></div> : messages.length === 0 ? <div className="empty-state"><span>02</span><p>Maya is ready. Generate a personal first message.</p></div> : messages.map((message, index) => (
              <article className={`message ${message.kind}`} key={`${message.kind}-${index}`}>
                <p>{message.copy}</p><small>{message.meta}</small>
              </article>
            ))}
          </div>

          <footer className="composer">
            <p>{nextAction}</p>
            <button className="primary" type="button" onClick={generateNext} disabled={!actionEnabled}>{actionLabel}</button>
          </footer>
        </article>

        <aside className="quality-card" aria-labelledby="quality-title">
          <header>
            <p className="section-label">Independent quality read</p>
            <h2 id="quality-title">How the conversation is landing</h2>
            <p>Deterministic assessment, kept separate from message generation.</p>
          </header>
          {!quality ? <div className="quality-empty"><div className="pulse" aria-hidden="true" /><p>Quality signals will appear after the first outbound message.</p></div> : (
            <div className="quality-content">
              <section className="summary"><div className="score-ring" aria-label={`Overall quality score ${quality.score} out of 100`}><strong>{quality.score}</strong><span>/ 100</span></div><div><p className="section-label">Thread summary</p><p>{quality.summary}</p></div></section>
              <div className="signals">{Object.entries(quality.signals).map(([label, score]) => <div className="signal" key={label}><span>{label}</span><div className="signal-track"><i style={{ width: `${score}%` }} /></div><strong>{score}</strong></div>)}</div>
              <section className="explanation"><p className="section-label">Why this reads well</p><p>{quality.explanation}</p></section>
            </div>
          )}
        </aside>
      </section>
      <p className="sr-only" aria-live="polite">{liveMessage}</p>
    </main>
  );
}
