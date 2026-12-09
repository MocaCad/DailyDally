// Bundles Python (Pyodide) into the app so the in-app Notebook works offline.
// Copies the Pyodide core from node_modules, downloads NumPy, matplotlib and their
// dependencies from the Pyodide CDN, checks every file against pyodide-lock.json,
// then runs a quick test in Node to prove NumPy and matplotlib really work.
import fs from "node:fs";
import path from "node:path";
import crypto from "node:crypto";
import { createRequire } from "node:module";

const require = createRequire(import.meta.url);
const SRC = path.dirname(require.resolve("pyodide/package.json"));
const VER = JSON.parse(fs.readFileSync(path.join(SRC, "package.json"), "utf8")).version;
const OUT = path.resolve("www/pyodide");
const CDN = `https://cdn.jsdelivr.net/pyodide/v${VER}/full/`;
const WANT = ["numpy", "matplotlib", "micropip"];

fs.rmSync(OUT, { recursive: true, force: true });
fs.mkdirSync(OUT, { recursive: true });
for (const f of ["pyodide.js", "pyodide.mjs", "pyodide.asm.mjs", "pyodide.asm.wasm", "python_stdlib.zip", "pyodide-lock.json"]) {
  fs.copyFileSync(path.join(SRC, f), path.join(OUT, f));
}
const lock = JSON.parse(fs.readFileSync(path.join(OUT, "pyodide-lock.json"), "utf8"));
const need = new Set();
const walk = (n) => {
  if (need.has(n)) return;
  const p = lock.packages[n];
  if (!p) throw new Error(`Package ${n} is not in pyodide-lock.json`);
  need.add(n);
  p.depends.forEach(walk);
};
WANT.forEach(walk);

let bytes = 0;
for (const n of [...need].sort()) {
  const { file_name, sha256 } = lock.packages[n];
  let buf = null;
  for (let attempt = 1; attempt <= 4 && !buf; attempt++) {
    try {
      const r = await fetch(CDN + file_name);
      if (!r.ok) throw new Error(`HTTP ${r.status}`);
      buf = Buffer.from(await r.arrayBuffer());
    } catch (e) {
      console.log(`  retry ${attempt} for ${file_name}: ${e.message}`);
      await new Promise((r) => setTimeout(r, 3000 * attempt));
    }
  }
  if (!buf) throw new Error(`Could not download ${file_name}`);
  const got = crypto.createHash("sha256").update(buf).digest("hex");
  if (got !== sha256) throw new Error(`Checksum mismatch for ${file_name}`);
  fs.writeFileSync(path.join(OUT, file_name), buf);
  bytes += buf.length;
  console.log(`ok ${file_name} (${(buf.length / 1e6).toFixed(1)} MB)`);
}
console.log(`Pyodide ${VER}: ${need.size} packages, ${(bytes / 1e6).toFixed(1)} MB of wheels`);

// Smoke test: the same packages the app loads, from the same folder.
const { loadPyodide } = require("pyodide");
const py = await loadPyodide({ indexURL: OUT + "/" });
await py.loadPackage(["numpy", "matplotlib"]);
const out = await py.runPythonAsync(`
import numpy as np, matplotlib, io
matplotlib.use("Agg")
import matplotlib.pyplot as plt
a = np.linalg.solve([[2, 1], [1, 3]], [3, 5])
plt.plot([0, 1, 2], [0, 1, 4]); b = io.BytesIO(); plt.savefig(b, format="png")
f"numpy {np.__version__}, matplotlib {matplotlib.__version__}, solve={a.round(3).tolist()}, png={len(b.getvalue())} bytes"
`);
console.log("Smoke test:", out);
if (!/png=\d{3,}/.test(out)) throw new Error("matplotlib did not draw");
