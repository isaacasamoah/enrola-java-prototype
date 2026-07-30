import { chromium } from "playwright";

const url = process.env.ENROLA_URL ?? "http://127.0.0.1:4175/";
const browser = await chromium.launch({ headless: true });
let failed = false;

async function assert(condition, message) {
  if (!condition) {
    failed = true;
    console.error(`FAIL: ${message}`);
  }
}

async function runJourney(viewport) {
  const page = await browser.newPage({ viewport });
  const errors = [];
  page.on("console", (message) => { if (message.type() === "error") errors.push(message.text()); });
  page.on("pageerror", (error) => errors.push(error.message));
  await page.goto(url, { waitUntil: "networkidle" });
  await page.getByRole("button", { name: "Import CRM lead" }).click();
  await page.getByText("Sent automatically").first().waitFor();
  await assert((await page.getByLabel("Overall quality score 84 out of 100").count()) === 1, `${viewport.width}px shows the import-triggered first quality read`);
  await page.getByRole("button", { name: "Advance Maya’s reply" }).click();
  await page.getByLabel("Overall quality score 89 out of 100").waitFor();
  await page.getByRole("button", { name: "Advance Maya’s reply" }).click();
  await page.getByLabel("Overall quality score 93 out of 100").waitFor();
  await page.getByRole("button", { name: "Advance Maya’s reply" }).click();
  await page.getByRole("button", { name: "Conversation complete" }).waitFor();

  const text = await page.locator("body").innerText();
  const metrics = await page.evaluate(() => ({ scrollWidth: document.documentElement.scrollWidth, clientWidth: document.documentElement.clientWidth }));
  await assert(text.includes("Sent automatically"), `${viewport.width}px shows automatic send language`);
  await assert(
    text.match(/Reply STOP to opt out\./g)?.length >= 3,
    `${viewport.width}px shows exact opt-out wording on every sent outbound`
  );
  await assert(text.includes("INDEPENDENT QUALITY READ") && text.includes("93"), `${viewport.width}px shows independent final quality`);
  await assert(text.includes("Maya is ready for a short course chat."), `${viewport.width}px reaches the next step`);
  await assert(new URL(page.url()).searchParams.has("conversation"), `${viewport.width}px retains the durable conversation locator`);
  await assert(metrics.scrollWidth === metrics.clientWidth, `${viewport.width}px has no horizontal page overflow`);
  await assert(errors.length === 0, `${viewport.width}px has no browser errors: ${errors.join(" | ")}`);

  await page.keyboard.press("Home");
  await page.keyboard.press("Tab");
  await assert(await page.locator(":focus-visible").count() === 1, `${viewport.width}px exposes a keyboard focus indicator`);
  await page.close();
}

async function runRefusalJourney() {
  const page = await browser.newPage({ viewport: { width: 1100, height: 900 } });
  const errors = [];
  page.on("console", (message) => { if (message.type() === "error") errors.push(message.text()); });
  page.on("pageerror", (error) => errors.push(error.message));
  await page.goto(url, { waitUntil: "networkidle" });
  await page.getByRole("button", { name: "Show refused proposal" }).click();

  await page.getByText("Message refused before send").waitFor();
  const text = await page.locator("body").innerText();
  await assert(text.includes("the course costs $499"), "refusal view shows the proposed unsafe text");
  await assert(text.includes("Unsupported price claim: $499"), "refusal view names the exact hard-rule failure");
  await assert(text.includes("No message was sent"), "refusal view makes non-delivery explicit");
  await assert(text.includes("Message refused"), "refusal leaves a coherent paused action");
  await assert(
    !text.includes("Sent automatically"),
    "refused proposal is never presented as sent"
  );
  await assert(errors.length === 0, `refusal view has no browser errors: ${errors.join(" | ")}`);
  await page.close();
}

try {
  await runJourney({ width: 1440, height: 960 });
  await runJourney({ width: 390, height: 844 });
  await runRefusalJourney();
} finally {
  await browser.close();
}

if (failed) process.exitCode = 1;
else console.log("Browser proof passed at desktop and phone widths.");
