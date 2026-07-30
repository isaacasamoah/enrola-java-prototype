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
  await assert(
    await page.locator(".masthead").getByRole("button", { name: "Start a new demo" }).isVisible(),
    `${viewport.width}px exposes the smaller new-demo control mid-conversation`
  );
  await assert((await page.getByLabel("Overall quality score 84 out of 100").count()) === 1, `${viewport.width}px shows the import-triggered first quality read`);
  await page.getByRole("button", { name: "Advance Maya’s reply" }).click();
  await page.getByLabel("Overall quality score 89 out of 100").waitFor();
  await page.getByRole("button", { name: "Advance Maya’s reply" }).click();
  await page.getByLabel("Overall quality score 93 out of 100").waitFor();
  await page.getByRole("button", { name: "Advance Maya’s reply" }).click();
  await page.locator(".composer").getByRole("button", { name: "Start a new demo" }).waitFor();
  await page.getByLabel("Overall quality score 92 out of 100").waitFor();

  const text = await page.locator("body").innerText();
  const metrics = await page.evaluate(() => ({ scrollWidth: document.documentElement.scrollWidth, clientWidth: document.documentElement.clientWidth }));
  await assert((await page.locator(".message").count()) === 7, `${viewport.width}px shows the seven-message completed journey`);
  await assert(text.includes("Sent automatically"), `${viewport.width}px shows automatic send language`);
  await assert(
    text.match(/Reply STOP to opt out\./g)?.length >= 4,
    `${viewport.width}px shows exact opt-out wording on every sent outbound`
  );
  await assert(text.includes("FIXTURE QUALITY EXAMPLE") && text.includes("92"), `${viewport.width}px shows the account-free fixture quality`);
  await assert(text.includes("No real guardrail check ran for this fixture."), `${viewport.width}px does not claim the fixture ran real guardrails`);
  await assert(text.includes("your short course chat about evening study in the Diploma of Community Services is confirmed"), `${viewport.width}px shows the completion confirmation`);
  await assert(text.includes("https://meet.example.invalid/diploma-community-services-chat"), `${viewport.width}px shows the meeting link`);
  await assert(text.includes("Maya’s course chat is confirmed, with a clear meeting link in the final message."), `${viewport.width}px reaches the next step`);
  await assert(new URL(page.url()).searchParams.has("conversation"), `${viewport.width}px retains the durable conversation locator`);
  await assert(
    await page.locator(".composer").getByRole("button", { name: "Start a new demo" }).isVisible(),
    `${viewport.width}px exposes the prominent new-demo control at completion`
  );
  await assert(metrics.scrollWidth === metrics.clientWidth, `${viewport.width}px has no horizontal page overflow`);
  await assert(errors.length === 0, `${viewport.width}px has no browser errors: ${errors.join(" | ")}`);

  const completedUrl = page.url();
  await page.locator(".composer").getByRole("button", { name: "Start a new demo" }).click();
  await assert(
    !new URL(page.url()).searchParams.has("conversation"),
    `${viewport.width}px clears the conversation locator on the start screen`
  );
  await assert(
    await page.getByRole("button", { name: "Import CRM lead" }).isEnabled(),
    `${viewport.width}px resets the start screen for a fresh import`
  );
  await page.getByRole("button", { name: "Import CRM lead" }).click();
  await page.getByText("Sent automatically").first().waitFor();
  await assert(
    page.url() !== completedUrl && new URL(page.url()).searchParams.has("conversation"),
    `${viewport.width}px imports a fresh conversation after reset`
  );
  await page.goBack();
  await page.getByRole("button", { name: "Start a new demo" }).last().waitFor();
  await assert(page.url() === completedUrl, `${viewport.width}px browser Back restores the prior conversation URL`);
  await assert(
    await page.locator(".message").count() === 7,
    `${viewport.width}px browser Back reloads the immutable completed conversation`
  );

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
  const refusedUrl = page.url();
  const text = await page.locator("body").innerText();
  await assert(text.includes("the course costs $499"), "refusal view shows the proposed unsafe text");
  await assert(text.includes("Unsupported price claim: $499"), "refusal view names the exact hard-rule failure");
  await assert(text.includes("No message was sent"), "refusal view makes non-delivery explicit");
  await assert(text.includes("Message refused"), "refusal leaves a coherent paused action");
  await assert(
    !text.includes("Sent automatically"),
    "refused proposal is never presented as sent"
  );
  await assert(
    await page.locator(".composer").getByRole("button", { name: "Start a new demo" }).isVisible(),
    "refused proposal exposes the prominent new-demo control"
  );
  await page.locator(".composer").getByRole("button", { name: "Start a new demo" }).click();
  await assert(
    !new URL(page.url()).searchParams.has("conversation"),
    "refused proposal returns to the root start screen"
  );
  await page.goBack();
  await page.getByText("Message refused before send").waitFor();
  await assert(page.url() === refusedUrl, "browser Back restores the refused-proposal conversation URL");
  await assert(errors.length === 0, `refusal view has no browser errors: ${errors.join(" | ")}`);
  await page.close();
}

try {
  for (const width of [1440, 1280, 1152, 1024, 900, 768, 390]) {
    await runJourney({ width, height: width === 390 ? 844 : 960 });
  }
  await runRefusalJourney();
} finally {
  await browser.close();
}

if (failed) process.exitCode = 1;
else console.log("Browser proof passed at 1440, 1280, 1152, 1024, 900, 768, and 390px.");
