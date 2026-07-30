import { mkdir } from "node:fs/promises";
import { chromium } from "playwright";

const url = process.env.ENROLA_URL ?? "http://127.0.0.1:4175/";
const screenshotDirectory = process.env.ENROLA_SCREENSHOT_DIRECTORY;
const widths = [1440, 1280, 1152, 1024, 900, 768, 390];
const browser = await chromium.launch({ headless: true });

try {
  if (screenshotDirectory) {
    await mkdir(screenshotDirectory, { recursive: true });
  }
  for (const width of widths) {
    await proveWidth(width);
  }
  console.log(`Layout proof passed at ${widths.join(", ")}px.`);
} finally {
  await browser.close();
}

async function proveWidth(width) {
  const page = await browser.newPage({
    viewport: { width, height: width === 390 ? 844 : 960 }
  });
  const errors = [];
  page.on("console", (message) => {
    if (message.type() === "error") errors.push(message.text());
  });
  page.on("pageerror", (error) => errors.push(error.message));
  await page.route("**/api/v1/local-demo/configuration", (route) =>
    route.fulfill({
      status: 200,
      contentType: "application/json",
      body: JSON.stringify({ generationProvider: "codex" })
    })
  );
  await page.route("**/api/v1/conversations/layout-proof", (route) =>
    route.fulfill({
      status: 200,
      contentType: "application/json",
      body: JSON.stringify(pendingConversation())
    })
  );

  await page.goto(`${url}?conversation=layout-proof`, { waitUntil: "domcontentloaded" });
  await page.getByText("Assessing…").waitFor();
  await page.getByLabel("Quick replies").waitFor();

  const layout = await page.evaluate(() => {
    const root = document.documentElement;
    const workspace = document.querySelector(".workspace");
    const conversation = document.querySelector(".conversation-card");
    const quality = document.querySelector(".quality-card");
    const replyForm = document.querySelector(".reply-form");
    const replyRow = document.querySelector(".reply-row");
    const send = replyRow?.querySelector("button");
    const chips = [...document.querySelectorAll(".quick-reply")];
    const card = conversation?.getBoundingClientRect();
    const withinCard = (element) => {
      if (!element || !card) return false;
      const rect = element.getBoundingClientRect();
      return rect.left >= card.left - 0.5 && rect.right <= card.right + 0.5;
    };
    const escaped = [...document.querySelectorAll("body *")]
      .filter((element) => {
        const style = getComputedStyle(element);
        if (style.position === "absolute" || style.position === "fixed") return false;
        const rect = element.getBoundingClientRect();
        return rect.left < -0.5 || rect.right > root.clientWidth + 0.5;
      })
      .map((element) => element.className || element.tagName)
      .slice(0, 10);
    const conversationBox = conversation?.getBoundingClientRect();
    const qualityBox = quality?.getBoundingClientRect();
    return {
      pageScrollWidth: root.scrollWidth,
      pageClientWidth: root.clientWidth,
      workspaceColumns: workspace ? getComputedStyle(workspace).gridTemplateColumns : "",
      sameRow: Boolean(
        conversationBox && qualityBox && Math.abs(conversationBox.top - qualityBox.top) < 2
      ),
      replyFormWithinCard: withinCard(replyForm),
      replyRowWithinCard: withinCard(replyRow),
      sendWithinCard: withinCard(send),
      chipsWithinCard: chips.every(withinCard),
      escaped
    };
  });

  requireCondition(
    layout.pageScrollWidth === layout.pageClientWidth,
    `${width}px page overflows horizontally: ${JSON.stringify(layout)}`
  );
  requireCondition(layout.replyFormWithinCard, `${width}px reply form escapes its card`);
  requireCondition(layout.replyRowWithinCard, `${width}px reply row escapes its card`);
  requireCondition(layout.sendWithinCard, `${width}px send button is clipped`);
  requireCondition(layout.chipsWithinCard, `${width}px quick replies escape their card`);
  requireCondition(layout.escaped.length === 0, `${width}px escaped elements: ${layout.escaped}`);
  requireCondition(
    width > 1180 ? layout.sameRow : !layout.sameRow,
    `${width}px does not use the expected fluid column layout`
  );
  requireCondition(errors.length === 0, `${width}px browser errors: ${errors.join(" | ")}`);

  if (screenshotDirectory) {
    await page.screenshot({
      path: `${screenshotDirectory}/layout-${width}.png`,
      fullPage: true
    });
  }
  await page.close();
}

function pendingConversation() {
  return {
    conversationId: "layout-proof",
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
      body: "Hi Maya — what would make evening study work for you? Reply STOP to opt out.",
      deliveryStatus: "SENT",
      sendMode: "AUTOMATIC",
      outboundPurpose: "CONTINUE_CONVERSATION",
      designVersion: "nepq-starter-v2",
      refusalReasons: [],
      occurredAt: "2026-07-31T03:00:00Z"
    }],
    evaluations: [],
    latestEvaluation: null,
    qualityStatus: "PENDING",
    nextAction: "WAIT_FOR_LEAD_REPLY"
  };
}

function requireCondition(condition, message) {
  if (!condition) throw new Error(message);
}
