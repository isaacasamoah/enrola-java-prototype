import { mkdir } from "node:fs/promises";
import { chromium } from "playwright";

if (process.env.ENROLA_RUN_CODEX_LATENCY_PROOF !== "true") {
  throw new Error("Set ENROLA_RUN_CODEX_LATENCY_PROOF=true for the managed-Codex proof.");
}

const url = process.env.ENROLA_URL ?? "http://127.0.0.1:4175/";
const screenshotDirectory = process.env.ENROLA_SCREENSHOT_DIRECTORY;
const browser = await chromium.launch({ headless: true });

try {
  if (screenshotDirectory) {
    await mkdir(screenshotDirectory, { recursive: true });
  }
  const page = await browser.newPage({ viewport: { width: 1280, height: 960 } });
  const errors = [];
  page.on("console", (message) => {
    if (message.type() === "error") errors.push(message.text());
  });
  page.on("pageerror", (error) => errors.push(error.message));

  await page.goto(url, { waitUntil: "networkidle" });
  const startedAt = performance.now();
  await page.getByRole("button", { name: "Import CRM lead" }).click();
  await page.getByText("Sent automatically", { exact: true }).waitFor({ timeout: 120_000 });
  await page.getByText("Assessing…").waitFor();
  const messageVisibleMs = Math.round(performance.now() - startedAt);
  requireCondition(
    await page.locator(".score-ring").count() === 0,
    "pending state displayed a score before assessment completed"
  );
  const pendingText = await page.locator(".quality-card").innerText();
  requireCondition(
    pendingText.includes("The latest message is already sent. No score exists"),
    "pending panel did not make post-send order and absent score explicit"
  );
  if (screenshotDirectory) {
    await page.screenshot({
      path: `${screenshotDirectory}/codex-pending.png`,
      fullPage: true
    });
  }

  await page.locator(".score-ring").waitFor({ timeout: 30_000 });
  const assessmentVisibleMs = Math.round(performance.now() - startedAt);
  const score = Number(await page.locator(".score-ring strong").innerText());
  requireCondition(Number.isInteger(score), "completed assessment did not render an integer score");
  requireCondition(errors.length === 0, `browser errors: ${errors.join(" | ")}`);
  if (screenshotDirectory) {
    await page.screenshot({
      path: `${screenshotDirectory}/codex-assessed.png`,
      fullPage: true
    });
  }

  console.log(JSON.stringify({
    messageVisibleMs,
    assessmentVisibleMs,
    assessmentLagMs: assessmentVisibleMs - messageVisibleMs,
    score
  }));
  await page.close();
} finally {
  await browser.close();
}

function requireCondition(condition, message) {
  if (!condition) throw new Error(message);
}
