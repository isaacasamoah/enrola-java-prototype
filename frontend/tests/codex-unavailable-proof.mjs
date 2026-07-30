import { chromium } from "playwright";

const url = process.env.ENROLA_URL ?? "http://127.0.0.1:4175/";
const screenshotPath = process.env.ENROLA_SCREENSHOT_PATH;
const browser = await chromium.launch({ headless: true });

function requireCondition(condition, message) {
  if (!condition) throw new Error(message);
}

try {
  const page = await browser.newPage({ viewport: { width: 1100, height: 900 } });
  const pageErrors = [];
  page.on("pageerror", (error) => pageErrors.push(error.message));

  await page.goto(url, { waitUntil: "networkidle" });
  await page.getByRole("button", { name: "Import CRM lead" }).click();
  await page.getByRole("alert")
    .getByText("conversation generation is unavailable")
    .waitFor({ timeout: 30_000 });

  const body = await page.locator("body").innerText();
  requireCondition(
    body.includes("conversation generation is unavailable"),
    "unavailable state is not visible"
  );
  requireCondition(
    await page.locator(".message").count() === 0,
    "failed import rendered a conversation message"
  );
  requireCondition(
    await page.getByRole("button", { name: "Import CRM lead" }).count() === 1,
    "failed import did not return to an importable state"
  );
  requireCondition(
    !new URL(page.url()).searchParams.has("conversation"),
    "failed import retained a conversation locator"
  );
  requireCondition(!body.includes("Sent automatically"), "failed import is presented as sent");
  requireCondition(pageErrors.length === 0, `page errors: ${pageErrors.join(" | ")}`);

  if (screenshotPath) {
    await page.screenshot({ path: screenshotPath, fullPage: true });
  }
  console.log("Codex unavailable browser proof passed.");
} finally {
  await browser.close();
}
