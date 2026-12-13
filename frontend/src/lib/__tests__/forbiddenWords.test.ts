import { existsSync, readdirSync, readFileSync, statSync } from "node:fs";
import { extname, join, resolve } from "node:path";
import { describe, expect, it } from "vitest";

const FRONTEND_ROOT = resolve(__dirname, "../../..");
const SCAN_TARGETS = [join(FRONTEND_ROOT, "src"), join(FRONTEND_ROOT, "public"), join(FRONTEND_ROOT, "index.html")];
const ALLOWED_EXTENSIONS = new Set([".ts", ".tsx", ".js", ".jsx", ".html", ".css", ".json", ".txt", ".xml", ".md"]);

// Constructed dynamically so raw repository greps over frontend/src never match this test file itself.
const FORBIDDEN_PATTERNS: { label: string; regex: RegExp }[] = [
  { label: "advance payment term", regex: new RegExp(["ab", "schl", "[aä]", "g"].join(""), "i") },
  { label: "reference solar discount percentage", regex: new RegExp(["1", "5\\s?%"].join("")) },
  { label: "reference supplier brand", regex: new RegExp(["em\\s+energie", "management"].join(""), "i") },
  { label: "reference contract number", regex: new RegExp(["VTR-", "2026-", "0482"].join(""), "i") },
  {
    label: "browser web storage usage",
    regex: new RegExp(["\\b(local", "Storage|session", "Storage)\\b"].join("")),
  },
];

function collectFiles(target: string): string[] {
  if (!existsSync(target)) return [];
  const stat = statSync(target);
  if (stat.isFile()) return [target];
  const files: string[] = [];
  for (const entry of readdirSync(target)) {
    const full = join(target, entry);
    const entryStat = statSync(full);
    if (entryStat.isDirectory()) {
      files.push(...collectFiles(full));
    } else if (ALLOWED_EXTENSIONS.has(extname(full))) {
      files.push(full);
    }
  }
  return files;
}

describe("normative forbidden-word and browser-storage scan", () => {
  it("contains zero forbidden demo-portal terms or Web Storage references across src, public, and index.html", () => {
    const files = SCAN_TARGETS.flatMap(collectFiles);
    expect(files.length).toBeGreaterThan(0);

    const violations: string[] = [];
    for (const file of files) {
      const content = readFileSync(file, "utf8");
      for (const { label, regex } of FORBIDDEN_PATTERNS) {
        const match = content.match(regex);
        if (match) {
          violations.push(`${file}: matched forbidden ${label} (${match[0]})`);
        }
      }
    }

    expect(violations).toEqual([]);
  });
});
