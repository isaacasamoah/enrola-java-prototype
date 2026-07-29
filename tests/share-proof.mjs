import { access } from "node:fs/promises";
import { resolve } from "node:path";
import { fileURLToPath, pathToFileURL } from "node:url";
import { chromium } from "playwright";

const artifact = fileURLToPath(new URL("../share/enrola-demo.html", import.meta.url));
await access(artifact);
const browser = await chromium.launch({ executablePath: "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome", headless: true });
let failed = false;

async function assert(condition, message) {
  if (!condition) {
    failed = true;
    console.error(`FAIL: ${message}`);
  }
}

async function exercise(viewport) {
  const page = await browser.newPage({ viewport });
  const errors = [];
  const requests = [];
  page.on("console", (message) => { if (message.type() === "error") errors.push(message.text()); });
  page.on("pageerror", (error) => errors.push(error.message));
  page.on("request", (request) => requests.push(request.url()));
  await page.goto(pathToFileURL(artifact).href, { waitUntil: "load" });
  if (viewport.width > 900) await page.screenshot({ path: resolve("evidence/share-desktop.png") });
  await assert(await page.getByRole("button", { name: "Import CRM lead" }).isVisible(), `${viewport.width}px shows the lead import control immediately`);
  await page.getByRole("button", { name: "Import CRM lead" }).click();
  await page.getByRole("button", { name: "Generate first message" }).click();
  await page.waitForTimeout(500);
  await page.getByRole("button", { name: "Generate next response" }).click();
  await page.waitForTimeout(500);
  await page.getByRole("button", { name: "Generate next response" }).click();
  await page.waitForTimeout(500);
  const text = await page.locator("body").innerText();
  const metrics = await page.evaluate(() => ({ scrollWidth: document.documentElement.scrollWidth, clientWidth: document.documentElement.clientWidth, workspaceTop: document.querySelector(".workspace")?.getBoundingClientRect().top ?? Infinity }));
  await assert(text.includes("Sent automatically · just now"), `${viewport.width}px preserves automatic-send language`);
  await assert(text.includes("Maya is ready for a short course chat."), `${viewport.width}px reaches the final next step`);
  await assert(text.includes("INDEPENDENT QUALITY READ") && text.includes("93"), `${viewport.width}px preserves the separate final quality read`);
  await assert(metrics.scrollWidth === metrics.clientWidth, `${viewport.width}px has no horizontal overflow`);
  await assert(errors.length === 0, `${viewport.width}px has no console errors: ${errors.join(" | ")}`);
  await assert(requests.every((url) => url.startsWith("file:") || url.startsWith("data:")), `${viewport.width}px makes no network request`);
  if (viewport.width > 900) await assert(metrics.workspaceTop < viewport.height, "desktop places the interactive workspace in the first viewport");
  await page.close();
}

try {
  await exercise({ width: 1440, height: 900 });
  await exercise({ width: 390, height: 844 });
} finally {
  await browser.close();
}

if (failed) process.exitCode = 1;
else console.log("Direct-file standalone demo proof passed at desktop and phone widths.");
