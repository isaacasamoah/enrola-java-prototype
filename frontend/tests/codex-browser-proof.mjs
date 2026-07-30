import { chromium } from "playwright";

const url = process.env.ENROLA_URL ?? "http://127.0.0.1:4175/";
const screenshotPath = process.env.ENROLA_SCREENSHOT_PATH;
const browser = await chromium.launch({ headless: true });

function requireCondition(condition, message) {
  if (!condition) throw new Error(message);
}

try {
  const page = await browser.newPage({ viewport: { width: 1440, height: 960 } });
  const errors = [];
  page.on("console", (message) => {
    if (message.type() === "error") errors.push(message.text());
  });
  page.on("pageerror", (error) => errors.push(error.message));

  await page.goto(url, { waitUntil: "networkidle" });
  await page.getByRole("button", { name: "Import CRM lead" }).click();
  await page.getByText("Sent automatically").first().waitFor({ timeout: 120_000 });
  await page.getByLabel("Overall quality score 84 out of 100").waitFor();

  for (const expectedScore of [89, 93]) {
    await page.getByRole("button", { name: "Advance Maya’s reply" }).click();
    await page.getByLabel(`Overall quality score ${expectedScore} out of 100`)
      .waitFor({ timeout: 120_000 });
  }
  await page.getByRole("button", { name: "Advance Maya’s reply" }).click();
  await page.getByRole("button", { name: "Conversation complete" })
    .waitFor({ timeout: 120_000 });
  await page.getByLabel("Overall quality score 92 out of 100").waitFor();

  const conversationId = new URL(page.url()).searchParams.get("conversation");
  requireCondition(conversationId, "browser URL does not retain the conversation id");

  const projection = await page.evaluate(async (id) => {
    const response = await fetch(`/api/v1/conversations/${encodeURIComponent(id)}`);
    if (!response.ok) throw new Error(`conversation read failed with ${response.status}`);
    return response.json();
  }, conversationId);
  const outbound = projection.messages.filter((message) => message.direction === "OUTBOUND");
  const renderedMessages = page.locator(".message");
  const renderedOutboundBodies = page.locator(".message.outbound > p");
  const renderedOutboundText = await renderedOutboundBodies.allTextContents();
  const renderedCompletion = renderedOutboundText.at(-1);
  const metrics = await page.evaluate(() => ({
    scrollWidth: document.documentElement.scrollWidth,
    clientWidth: document.documentElement.clientWidth
  }));

  requireCondition(projection.status === "BOOKING_COMPLETE", "conversation did not complete");
  requireCondition(projection.bookingIntent.status === "ACCEPTED", "booking was not accepted");
  requireCondition(projection.nextAction === "COURSE_CHAT_ACCEPTED", "next action is not complete");
  requireCondition(projection.messages.length === 7, "completed journey does not contain seven messages");
  requireCondition(outbound.length === 4, "completed journey does not contain four outbounds");
  requireCondition(
    await renderedMessages.count() === 7,
    "browser does not render all seven conversation messages"
  );
  requireCondition(
    await renderedOutboundBodies.count() === 4,
    "browser does not render all four outbound messages"
  );
  requireCondition(
    renderedOutboundText.every((body) => body.endsWith("Reply STOP to opt out.")),
    "at least one rendered outbound is missing the exact opt-out ending"
  );
  requireCondition(
    renderedCompletion?.toLowerCase().includes("confirm"),
    "rendered completion does not clearly confirm the course chat"
  );
  requireCondition(
    renderedCompletion?.includes("https://meet.example.invalid/diploma-community-services-chat"),
    "rendered completion does not contain the supplied meeting URL"
  );
  requireCondition(
    outbound.every((message) => message.deliveryStatus === "SENT"),
    "at least one outbound was not sent"
  );
  requireCondition(
    outbound.every((message) => message.body.endsWith("Reply STOP to opt out.")),
    "at least one sent outbound is missing the exact opt-out ending"
  );
  requireCondition(
    JSON.stringify(outbound.map((message) => message.outboundPurpose))
      === JSON.stringify([
        "CONTINUE_CONVERSATION",
        "CONTINUE_CONVERSATION",
        "OFFER_BOOKING",
        "COMPLETE_BOOKING"
      ]),
    "outbound purposes do not match the complete journey"
  );
  requireCondition(
    outbound.at(-1).body.includes("https://meet.example.invalid/diploma-community-services-chat"),
    "completion proposal does not contain the supplied meeting URL"
  );
  requireCondition(
    outbound.every((message) => typeof message.designVersion === "string" && message.designVersion.length > 0),
    "at least one Codex proposal is missing designVersion provenance"
  );
  requireCondition(
    new Set(outbound.map((message) => message.designVersion)).size === 1,
    "one journey contains mixed conversation-design versions"
  );
  requireCondition(metrics.scrollWidth === metrics.clientWidth, "page has horizontal overflow");
  requireCondition(errors.length === 0, `browser errors: ${errors.join(" | ")}`);

  await page.keyboard.press("Home");
  await page.keyboard.press("Tab");
  requireCondition(
    await page.locator(":focus-visible").count() === 1,
    "page does not expose a keyboard focus indicator"
  );

  if (screenshotPath) {
    await page.screenshot({ path: screenshotPath, fullPage: true });
  }
  console.log(JSON.stringify({
    conversationId,
    status: projection.status,
    bookingStatus: projection.bookingIntent.status,
    outboundPurposes: outbound.map((message) => message.outboundPurpose),
    designVersions: outbound.map((message) => message.designVersion),
    transcript: projection.messages.map((message) => ({
      direction: message.direction,
      purpose: message.outboundPurpose,
      body: message.body
    })),
    exactOptOutEndings: outbound.length,
    finalMeetingUrl: true
  }));
} finally {
  await browser.close();
}
