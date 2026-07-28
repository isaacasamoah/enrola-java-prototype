const stages = [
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

const importButton = document.querySelector("#import-button");
const progressButton = document.querySelector("#progress-button");
const thread = document.querySelector("#thread");
let stage = -1;

importButton.addEventListener("click", () => {
  document.querySelector("#lead-name").textContent = "Maya Chen";
  document.querySelector("#lead-detail").textContent = "Diploma of Community Services · Career changer · Prefers evenings";
  document.querySelector("#facts").hidden = false;
  thread.innerHTML = '<div class="empty-state"><span>02</span><p>Maya is ready. Generate a personal first message.</p></div>';
  importButton.textContent = "Lead imported";
  importButton.disabled = true;
  progressButton.disabled = false;
  document.querySelector("#next-action").textContent = "The outbound message will send automatically.";
});

progressButton.addEventListener("click", async () => {
  stage += 1;
  if (stage === 0) thread.innerHTML = "";
  progressButton.disabled = true;
  addMessage("outbound", stages[stage].outbound, "Sent automatically · just now");
  updateQuality(stages[stage]);
  progressButton.textContent = "Waiting for Maya…";
  document.querySelector("#next-action").textContent = "Quality updated independently from generation.";
  await new Promise(resolve => setTimeout(resolve, 450));
  addMessage("inbound", stages[stage].inbound, "Maya · just now");
  if (stage < stages.length - 1) {
    progressButton.textContent = "Generate next response";
    progressButton.disabled = false;
    document.querySelector("#next-action").textContent = "Maya replied. The next response will send automatically.";
  } else {
    progressButton.textContent = "Conversation complete";
    document.querySelector("#next-action").textContent = "Maya is ready for a short course chat.";
  }
});

function addMessage(kind, copy, meta) {
  const article = document.createElement("article");
  article.className = `message ${kind}`;
  article.innerHTML = `<p></p><small></small>`;
  article.querySelector("p").textContent = copy;
  article.querySelector("small").textContent = meta;
  thread.append(article);
  thread.scrollTop = thread.scrollHeight;
}

function updateQuality(data) {
  document.querySelector("#quality-empty").hidden = true;
  document.querySelector("#quality-content").hidden = false;
  document.querySelector("#overall-score").textContent = data.score;
  document.querySelector("#summary-copy").textContent = data.summary;
  document.querySelector("#explanation-copy").textContent = data.explanation;
  document.querySelector("#signals").innerHTML = Object.entries(data.signals).map(([label, score]) =>
    `<div class="signal"><span>${label}</span><div class="signal-track"><i style="width:${score}%"></i></div><strong>${score}</strong></div>`
  ).join("");
}
