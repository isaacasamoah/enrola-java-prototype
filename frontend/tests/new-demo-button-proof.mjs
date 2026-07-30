import { chromium } from "playwright";

const url = process.env.ENROLA_URL ?? "http://127.0.0.1:5174/";
const screenshotDirectory = process.env.ENROLA_SCREENSHOT_DIRECTORY;
const browser = await chromium.launch({ headless: true });
const viewports = [
  { width: 1180, height: 900 },
  { width: 390, height: 844 }
];

try {
  for (const viewport of viewports) {
    await proveCompletedConversation(viewport);
    await proveOptedOutConversation(viewport);
    await proveRefusedProposal("local", viewport);
    await proveRefusedProposal("codex", viewport);
  }
  console.log("New-demo browser proof passed for both providers at desktop and phone widths.");
} finally {
  await browser.close();
}

async function proveCompletedConversation(viewport) {
  const { page, errors, requests } = await openPage("local", viewport);
  await importLead(page);
  await requireMidConversationControl(page, "local", viewport.width);
  const firstConversationUrl = page.url();

  await page.getByRole("button", { name: "Advance Maya’s reply" }).click();
  await page.getByText("Maya’s course chat is confirmed, with a clear meeting link in the final message.")
    .waitFor();
  await requireProminentControl(page, "completed", viewport.width);
  await capture(page, `new-demo-local-completed-${viewport.width}.png`);

  await startAgain(page, viewport.width);
  await importLead(page);
  requireCondition(page.url() !== firstConversationUrl, `${viewport.width}px fresh import reused the old URL`);
  await page.goBack();
  await page.getByText("Maya’s course chat is confirmed, with a clear meeting link in the final message.")
    .waitFor();
  requireCondition(page.url() === firstConversationUrl, `${viewport.width}px Back did not restore the completed URL`);
  requireCondition(
    await page.locator(".message").count() === 3,
    `${viewport.width}px Back did not reload the immutable completed conversation`
  );
  await requireHealthyPage(page, errors, requests, "local completion", viewport.width);
  await page.close();
}

async function proveOptedOutConversation(viewport) {
  const { page, errors, requests } = await openPage("codex", viewport);
  await importLead(page);
  await requireMidConversationControl(page, "codex", viewport.width);
  await page.getByLabel("Reply as Maya").fill(" STOP ");
  await page.getByRole("button", { name: "Send reply" }).click();
  await page.locator(".composer").getByText("Maya opted out. No further message can send.").waitFor();
  const firstConversationUrl = page.url();
  await requireProminentControl(page, "opted-out", viewport.width);
  await capture(page, `new-demo-codex-opted-out-${viewport.width}.png`);

  await startAgain(page, viewport.width);
  await importLead(page);
  requireCondition(page.url() !== firstConversationUrl, `${viewport.width}px Codex fresh import reused the old URL`);
  await page.goBack();
  await page.locator(".composer").getByText("Maya opted out. No further message can send.").waitFor();
  requireCondition(page.url() === firstConversationUrl, `${viewport.width}px Back did not restore the opted-out URL`);
  requireCondition(
    await page.getByText(" STOP ", { exact: true }).count() === 1,
    `${viewport.width}px Back did not reload Maya’s immutable STOP reply`
  );
  await requireHealthyPage(page, errors, requests, "Codex opt-out", viewport.width);
  await page.close();
}

async function proveRefusedProposal(provider, viewport) {
  const { page, errors, requests } = await openPage(provider, viewport);
  await page.getByRole("button", { name: "Show refused proposal" }).click();
  await page.getByText("Message refused before send").waitFor();
  const refusedUrl = page.url();
  await requireProminentControl(page, `${provider} refused`, viewport.width);
  await capture(page, `new-demo-${provider}-refused-${viewport.width}.png`);

  await startAgain(page, viewport.width);
  await page.goBack();
  await page.getByText("Message refused before send").waitFor();
  requireCondition(page.url() === refusedUrl, `${viewport.width}px Back did not restore the ${provider} refusal URL`);
  requireCondition(
    await page.getByText("Unsupported price claim: $499").count() === 1,
    `${viewport.width}px Back did not reload the immutable ${provider} refusal`
  );
  await requireHealthyPage(page, errors, requests, `${provider} refusal`, viewport.width);
  await page.close();
}

async function openPage(provider, viewport) {
  const page = await browser.newPage({ viewport });
  const errors = [];
  page.on("console", (message) => {
    if (message.type() === "error") errors.push(message.text());
  });
  page.on("pageerror", (error) => errors.push(error.message));
  const requests = await installApi(page, provider);
  await page.goto(url, { waitUntil: "networkidle" });
  return { page, errors, requests };
}

async function importLead(page) {
  await page.getByRole("button", { name: "Import CRM lead" }).click();
  await page.getByText("Sent automatically").first().waitFor();
}

async function requireMidConversationControl(page, provider, width) {
  requireCondition(
    await page.locator(".masthead").getByRole("button", { name: "Start a new demo" }).isVisible(),
    `${width}px ${provider} conversation hides the smaller header control`
  );
}

async function requireProminentControl(page, state, width) {
  requireCondition(
    await page.locator(".composer").getByRole("button", { name: "Start a new demo" }).isVisible(),
    `${width}px ${state} state hides the prominent new-demo control`
  );
}

async function startAgain(page, width) {
  await page.locator(".composer").getByRole("button", { name: "Start a new demo" }).click();
  requireCondition(
    !new URL(page.url()).searchParams.has("conversation"),
    `${width}px start-again navigation retained the conversation query parameter`
  );
  const importButton = page.getByRole("button", { name: "Import CRM lead" });
  requireCondition(await importButton.isEnabled(), `${width}px start screen is not ready for a fresh import`);
  requireCondition(await importButton.evaluate((button) => button === document.activeElement),
    `${width}px start-again navigation did not move focus to Import CRM lead`);
  requireCondition(
    await page.getByRole("button", { name: "Start a new demo" }).count() === 0,
    `${width}px start screen retained conversation-scoped controls`
  );
}

async function requireHealthyPage(page, errors, requests, state, width) {
  const metrics = await page.evaluate(() => ({
    scrollWidth: document.documentElement.scrollWidth,
    clientWidth: document.documentElement.clientWidth
  }));
  requireCondition(metrics.scrollWidth === metrics.clientWidth, `${width}px ${state} view has horizontal overflow`);
  requireCondition(errors.length === 0, `${width}px ${state} view has browser errors: ${errors.join(" | ")}`);
  requireCondition(requests.every((request) => request.method !== "DELETE"), `${state} attempted to delete a conversation`);
}

async function capture(page, name) {
  if (screenshotDirectory) {
    await page.screenshot({ path: `${screenshotDirectory}/${name}`, fullPage: true });
  }
}

async function installApi(page, provider) {
  const conversations = new Map();
  const requests = [];
  let importCount = 0;

  await page.route("**/api/v1/**", async (route) => {
    const request = route.request();
    const path = new URL(request.url()).pathname;
    requests.push({ method: request.method(), path });

    if (path === "/api/v1/local-demo/configuration") {
      return fulfill(route, { generationProvider: provider });
    }

    if (request.method() === "POST" && path === "/api/v1/local-demo/scenarios/maya/import") {
      const id = `${provider}-conversation-${++importCount}`;
      const view = activeConversation(id);
      conversations.set(id, view);
      return fulfill(route, view);
    }

    if (
      request.method() === "POST"
      && path === "/api/v1/local-demo/scenarios/maya/refused-price/import"
    ) {
      const id = `${provider}-refused-${++importCount}`;
      const view = refusedConversation(id);
      conversations.set(id, view);
      return fulfill(route, view);
    }

    const loadMatch = path.match(/^\/api\/v1\/conversations\/([^/]+)$/);
    if (request.method() === "GET" && loadMatch) {
      return fulfillStored(route, conversations, decodeURIComponent(loadMatch[1]));
    }

    const replyMatch = path.match(/^\/api\/v1\/local-demo\/conversations\/([^/]+)\/replies$/);
    if (request.method() === "POST" && replyMatch) {
      const id = decodeURIComponent(replyMatch[1]);
      const previous = conversations.get(id);
      if (!previous) return fulfill(route, { error: "conversation not found" }, 404);
      const body = JSON.parse(request.postData() ?? "{}");
      const view = optedOutConversation(previous, body.text);
      conversations.set(id, view);
      return fulfill(route, view);
    }

    const advanceMatch = path.match(/^\/api\/v1\/local-demo\/conversations\/([^/]+)\/next-reply$/);
    if (request.method() === "POST" && advanceMatch) {
      const id = decodeURIComponent(advanceMatch[1]);
      const previous = conversations.get(id);
      if (!previous) return fulfill(route, { error: "conversation not found" }, 404);
      const view = completedConversation(previous);
      conversations.set(id, view);
      return fulfill(route, view);
    }

    return fulfill(route, { error: `unexpected proof request: ${request.method()} ${path}` }, 500);
  });

  return requests;
}

function fulfillStored(route, conversations, id) {
  const view = conversations.get(id);
  return view
    ? fulfill(route, view)
    : fulfill(route, { error: "conversation not found" }, 404);
}

function fulfill(route, body, status = 200) {
  return route.fulfill({
    status,
    contentType: "application/json",
    body: JSON.stringify(body)
  });
}

function activeConversation(id) {
  return conversation(id, {
    status: "AWAITING_REPLY",
    nextAction: "WAIT_FOR_LEAD_REPLY",
    messages: [outbound(`${id}-message-1`, "Hi Maya — would evening study suit you? Reply STOP to opt out.")]
  });
}

function completedConversation(previous) {
  return {
    ...previous,
    status: "BOOKING_COMPLETE",
    nextAction: "COURSE_CHAT_ACCEPTED",
    bookingIntent: { status: "ACCEPTED", completedAt: "2026-07-30T05:02:00Z" },
    messages: [
      ...previous.messages,
      inbound(`${previous.conversationId}-message-2`, "Yes, let’s book a chat"),
      outbound(
        `${previous.conversationId}-message-3`,
        "Your course chat is confirmed: https://meet.example.invalid/chat. Reply STOP to opt out.",
        "COMPLETE_BOOKING"
      )
    ]
  };
}

function optedOutConversation(previous, text) {
  return {
    ...previous,
    consent: { status: "OPTED_OUT", active: false, optedOutAt: "2026-07-30T05:01:00Z" },
    status: "OPTED_OUT",
    nextAction: "DO_NOT_SEND",
    messages: [...previous.messages, inbound(`${previous.conversationId}-message-2`, text)]
  };
}

function refusedConversation(id) {
  return conversation(id, {
    status: "READY_TO_SEND",
    nextAction: "PROCESS_NEXT_ACTION",
    messages: [{
      ...outbound(`${id}-message-1`, "The course costs $499. Reply STOP to opt out."),
      deliveryStatus: "REFUSED",
      sendMode: null,
      refusalReasons: [{
        code: "UNSUPPORTED_CONSTRAINED_FACT",
        detail: "Unsupported price claim: $499"
      }]
    }]
  });
}

function conversation(id, overrides) {
  return {
    conversationId: id,
    lead: {
      id: "lead-1",
      externalLeadId: "crm-1",
      name: "Maya Chen",
      course: "Diploma of Community Services",
      situation: "Career changer working full time",
      studyPreference: "Prefers evenings"
    },
    consent: { status: "ACTIVE", active: true, optedOutAt: null },
    bookingIntent: { status: "NOT_OFFERED", completedAt: null },
    evaluations: [],
    latestEvaluation: null,
    qualityStatus: "PENDING",
    ...overrides
  };
}

function outbound(id, body, outboundPurpose = "CONTINUE_CONVERSATION") {
  return {
    id,
    direction: "OUTBOUND",
    body,
    deliveryStatus: "SENT",
    sendMode: "AUTOMATIC",
    outboundPurpose,
    designVersion: null,
    refusalReasons: [],
    occurredAt: "2026-07-30T05:00:00Z"
  };
}

function inbound(id, body) {
  return {
    id,
    direction: "INBOUND",
    body,
    deliveryStatus: "RECEIVED",
    sendMode: null,
    outboundPurpose: null,
    designVersion: null,
    refusalReasons: [],
    occurredAt: "2026-07-30T05:01:00Z"
  };
}

function requireCondition(condition, message) {
  if (!condition) throw new Error(message);
}
