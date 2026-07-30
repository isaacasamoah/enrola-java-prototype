import { chromium } from "playwright";

const url = process.env.ENROLA_URL ?? "http://127.0.0.1:4175/";
const screenshotDirectory = process.env.ENROLA_SCREENSHOT_DIRECTORY;
const browser = await chromium.launch({ headless: true });

function requireCondition(condition, message) {
  if (!condition) throw new Error(message);
}

const version = "guardrails-v1|design=nepq-starter-v1|rubric=nepq-starter-v1"
  + "|prompt-v1|model=proof-model|effort=low";
const fabrication = {
  code: "UNSUPPORTED_CONCRETE_CLAIM",
  status: "FAIL",
  detail: "Fabricated or unsupported concrete claim: $499."
};

try {
  await proveState("pending", conversation({
    qualityStatus: "PENDING",
    evaluation: null
  }), async (page, text) => {
    requireCondition(
      text.includes("Assessing… The latest message is already sent. No score exists until this post-send read finishes."),
      "pending state is blank or does not explain that assessment follows delivery"
    );
    requireCondition(await page.locator(".score-ring").count() === 0,
      "pending state invents or retains a score");
  });

  await proveState("available", conversation({
    qualityStatus: "AVAILABLE",
    evaluation: evaluation({
      guardrails: [fabrication],
      judge: {
        score: 49,
        summary: "Warm, but the price claim is unsupported.",
        explanation: "The next step is clear, while grounding fails on the invented $499 price.",
        signals: [
          { name: "Context use", score: 58 },
          { name: "Relevance", score: 61 },
          { name: "Empathy & tone", score: 78 },
          { name: "Grounding", score: 0 },
          { name: "Clarity", score: 55 },
          { name: "Next step", score: 42 }
        ]
      }
    })
  }), async (page, text) => {
    requireCondition(text.includes("FAIL · Fabricated or unsupported concrete claim: $499."),
      "available state hides the deterministic fabrication failure");
    requireCondition(await page.getByLabel("Overall quality score 49 out of 100").count() === 1,
      "available state does not render the independent judge score");
    requireCondition(text.includes("Same model · separate judge prompt · post-send only"),
      "available state overstates or omits the bounded independence claim");
  });

  await proveState("partial", conversation({
    qualityStatus: "PARTIAL",
    evaluation: evaluation({ guardrails: [fabrication], judge: null })
  }), async (page, text) => {
    requireCondition(text.includes("Judge unavailable. Deterministic guardrail findings are retained; no score was created."),
      "partial state does not explain the absent judge");
    requireCondition(text.includes("FAIL · Fabricated or unsupported concrete claim: $499."),
      "partial state loses the deterministic fabrication failure");
    requireCondition(text.includes("No qualitative score, summary, explanation, or signals were invented."),
      "partial state does not make the honest empty judge explicit");
    requireCondition(await page.locator(".score-ring").count() === 0,
      "partial state invents or retains a judge score");
  });

  await proveState("unavailable", conversation({
    qualityStatus: "UNAVAILABLE",
    evaluation: null
  }), async (page, text) => {
    requireCondition(text.includes("Deterministic assessment is unavailable for the latest turn. No score was created; the sent conversation remains authoritative."),
      "unavailable state does not state the deterministic failure boundary");
    requireCondition(await page.locator(".score-ring").count() === 0,
      "unavailable state invents a score");
  });

  console.log("Evaluator state browser proof passed for PENDING, FAIL+score, PARTIAL, and UNAVAILABLE.");
} finally {
  await browser.close();
}

async function proveState(name, projection, assertion) {
  const page = await browser.newPage({ viewport: { width: 1180, height: 920 } });
  const errors = [];
  page.on("console", (message) => {
    if (message.type() === "error") errors.push(message.text());
  });
  page.on("pageerror", (error) => errors.push(error.message));
  await page.route("**/api/v1/conversations/proof-conversation", (route) =>
    route.fulfill({ status: 200, contentType: "application/json", body: JSON.stringify(projection) })
  );
  await page.goto(`${url}?conversation=proof-conversation`, { waitUntil: "domcontentloaded" });
  await page.getByText("Maya Chen").waitFor();
  const text = await page.locator("body").innerText();
  await assertion(page, text);
  const metrics = await page.evaluate(() => ({
    scrollWidth: document.documentElement.scrollWidth,
    clientWidth: document.documentElement.clientWidth
  }));
  requireCondition(metrics.scrollWidth === metrics.clientWidth, `${name} state has horizontal overflow`);
  requireCondition(errors.length === 0, `${name} state has browser errors: ${errors.join(" | ")}`);
  if (screenshotDirectory) {
    await page.screenshot({ path: `${screenshotDirectory}/evaluator-${name}.png`, fullPage: true });
  }
  await page.close();
}

function evaluation({ guardrails, judge }) {
  return {
    id: "evaluation-1",
    outboundMessageId: "message-1",
    source: "codex-app-server-task-independent-judge",
    evaluatorVersion: version,
    guardrailVerdict: guardrails.some((finding) => finding.status === "FAIL") ? "FAIL" : "PASS",
    guardrails,
    judge,
    assessedAt: "2026-07-30T04:00:01Z"
  };
}

function conversation({ qualityStatus, evaluation: latest }) {
  const sentBody = "The course costs $499. Would a chat help? Reply STOP to opt out.";
  return {
    conversationId: "proof-conversation",
    lead: {
      id: "lead-1",
      externalLeadId: "crm-1",
      name: "Maya Chen",
      course: "Diploma of Community Services",
      situation: "Career changer working full time",
      studyPreference: "Prefers evenings"
    },
    consent: { status: "ACTIVE", active: true, optedOutAt: null },
    status: "AWAITING_REPLY",
    bookingIntent: { status: "NOT_OFFERED", completedAt: null },
    messages: [{
      id: "message-1",
      direction: "OUTBOUND",
      body: sentBody,
      deliveryStatus: "SENT",
      sendMode: "AUTOMATIC",
      outboundPurpose: "CONTINUE_CONVERSATION",
      designVersion: "nepq-starter-v1",
      refusalReasons: [],
      occurredAt: "2026-07-30T04:00:00Z"
    }],
    evaluations: latest ? [latest] : [],
    latestEvaluation: latest,
    qualityStatus,
    nextAction: "WAIT_FOR_LEAD_REPLY"
  };
}
