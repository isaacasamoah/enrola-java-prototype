import { mkdir, readFile, writeFile } from "node:fs/promises";
import { resolve } from "node:path";

const projectRoot = resolve(import.meta.dirname, "..");
const distDirectory = resolve(projectRoot, "dist");
const shareDirectory = resolve(projectRoot, "share");
const outputPath = resolve(shareDirectory, "enrola-demo.html");
const index = await readFile(resolve(distDirectory, "index.html"), "utf8");
const cssMatch = index.match(/<link rel="stylesheet"[^>]*href="([^"]+)"[^>]*>/);
const scriptMatch = index.match(/<script type="module"[^>]*src="([^"]+)"[^>]*><\/script>/);

if (!cssMatch || !scriptMatch) throw new Error("Expected Vite CSS and JavaScript assets were not found.");

const css = await readFile(resolve(distDirectory, cssMatch[1].replace(/^\//, "")), "utf8");
const script = await readFile(resolve(distDirectory, scriptMatch[1].replace(/^\//, "")), "utf8");
const standalone = index
  .replace(cssMatch[0], () => `<style>\n${css}\n</style>`)
  .replace(scriptMatch[0], () => `<script type="module">\n${script}\n</script>`);

await mkdir(shareDirectory, { recursive: true });
await writeFile(outputPath, standalone, "utf8");
console.log(`Standalone Enrola demo written to ${outputPath}`);
