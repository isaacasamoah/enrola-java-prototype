export type SignalName =
  | "Context use"
  | "Relevance"
  | "Empathy & tone"
  | "Grounding"
  | "Clarity"
  | "Next step";

export type Stage = {
  outbound: string;
  inbound: string;
  score: number;
  summary: string;
  explanation: string;
  signals: Record<SignalName, number>;
};

export const lead = {
  name: "Maya Chen",
  detail: "Diploma of Community Services · Career changer · Prefers evenings"
} as const;

export const stages: readonly Stage[] = [
  {
    outbound: "Hi Maya — I saw you’re exploring Enrola’s Diploma of Community Services. You mentioned wanting a career change without stepping away from work. Would evening study be the easiest place to start?",
    inbound: "Yes, evenings would be ideal. I’m working full time at the moment.",
    score: 84,
    summary: "A specific, considerate opening that makes it easy for Maya to respond.",
    explanation: "The message uses Maya’s course interest and work situation without overplaying familiarity. It asks one low-effort question and makes no unsupported claim.",
    signals: { "Context use": 92, Relevance: 90, "Empathy & tone": 82, Grounding: 88, Clarity: 86, "Next step": 75 }
  },
  {
    outbound: "That makes sense. The evening option is designed for people balancing work, with classes two nights a week. Would it help if I shared what a typical week looks like?",
    inbound: "That would help. I’m also wondering how long the course takes.",
    score: 89,
    summary: "The conversation is becoming more useful while staying paced around Maya’s questions.",
    explanation: "The response acknowledges her constraint, adds one relevant detail from the mocked course record, and offers a useful next step instead of pushing for commitment.",
    signals: { "Context use": 94, Relevance: 93, "Empathy & tone": 86, Grounding: 91, Clarity: 90, "Next step": 82 }
  },
  {
    outbound: "Absolutely. The standard pathway is 18 months part time. A typical week has two evening classes plus flexible self-paced work. If that feels manageable, I can help you book a short course chat to talk through the timetable.",
    inbound: "That sounds manageable. A short chat would be great.",
    score: 93,
    summary: "Maya has moved from initial interest to a clear, comfortable next step.",
    explanation: "The answer directly resolves both questions with grounded details, keeps the tone reassuring, and offers a proportionate next step that Maya accepts.",
    signals: { "Context use": 96, Relevance: 96, "Empathy & tone": 90, Grounding: 95, Clarity: 94, "Next step": 90 }
  }
];
