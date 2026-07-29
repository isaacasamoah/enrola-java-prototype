import { chromium } from "playwright";

const url = process.env.ENROLA_URL ?? "http://127.0.0.1:4175/";
const executablePath = "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome";
const browser = await chromium.launch({ executablePath, headless: true });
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

try {
  await runJourney({ width: 1440, height: 960 });
  await runJourney({ width: 390, height: 844 });
} finally {
  await browser.close();
}

if (failed) process.exitCode = 1;
else console.log("Browser proof passed at desktop and phone widths.");
