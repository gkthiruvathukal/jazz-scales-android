#!/usr/bin/env node
// Generates app/src/test/resources/sequence-fixtures.json from the web app's real sequence.ts, so the
// Kotlin port (Scales.kt: sequenceForChart) can be checked against it note for note.
//
//   node tools/gen-sequence-fixtures.mjs [path/to/jazz-patterns/projects/web]
//
// Needs Node 22.18+ (runs TypeScript directly). Re-run whenever scales.json or sequence.ts changes,
// and commit the result. The fixture records a hash of scales.json so the test can tell it is stale.
import { createHash } from "node:crypto";
import { readFileSync, writeFileSync } from "node:fs";
import { dirname, resolve } from "node:path";
import { fileURLToPath, pathToFileURL } from "node:url";

const here = dirname(fileURLToPath(import.meta.url));
const root = resolve(here, "..");
const web = resolve(process.argv[2] ?? resolve(root, "../jazz-patterns/projects/web"));

const scalesPath = resolve(root, "app/src/main/assets/scales.json");
const webScalesPath = resolve(web, "src/data/scales.json");
const scalesText = readFileSync(scalesPath, "utf8");
if (scalesText !== readFileSync(webScalesPath, "utf8")) {
  console.error(`The app's scales.json differs from the web app's (${webScalesPath}). Re-copy it first.`);
  process.exit(1);
}

const { sequenceForChart, INTERVAL_PATTERNS } = await import(pathToFileURL(resolve(web, "src/sequence.ts")).href);
const data = JSON.parse(scalesText);

// One note = every field of scales.json, in the same order the Kotlin test encodes them.
const enc = (n) =>
  [n.name, n.accidental, n.octave, n.midi, n.sharp_name, n.sharp_accidental, n.flat_name, n.flat_accidental].join("|");

const cases = {};
for (const chart of data.charts) {
  for (const p of INTERVAL_PATTERNS) {
    const seq = sequenceForChart(chart, p.id);
    cases[`${chart.key}|${chart.scale}|${p.id}`] = { notes: seq.notes.map(enc).join(";"), labels: seq.labels.join(";") };
  }
}

const out = {
  scalesSha256: createHash("sha256").update(scalesText).digest("hex"),
  patterns: INTERVAL_PATTERNS.map((p) => p.id),
  count: Object.keys(cases).length,
  cases,
};
const outPath = resolve(root, "app/src/test/resources/sequence-fixtures.json");
writeFileSync(outPath, JSON.stringify(out));
console.log(`Wrote ${out.count} cases to ${outPath}`);
