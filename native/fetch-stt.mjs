// Puts DailyDally's offline speech-to-text into www/stt/ (run by the APK and website builds):
//   transformers.js + ONNX Runtime (from npm, versions pinned in package.json)
//   Whisper tiny.en, 8-bit (from Hugging Face, each model file checked against Hugging Face's own SHA-256)
import fs from "node:fs";
import path from "node:path";
import crypto from "node:crypto";

const root = path.resolve(import.meta.dirname, "..");
const out = path.join(root, "www", "stt");
const modelDir = path.join(out, "models", "whisper-tiny.en");
const tjs = path.join(root, "node_modules", "@huggingface", "transformers", "dist");
const ort = path.join(root, "node_modules", "onnxruntime-web", "dist");

// The ONNX Runtime files must be the exact version transformers.js was built with.
const want = JSON.parse(fs.readFileSync(path.join(root, "node_modules", "@huggingface", "transformers", "package.json"))).dependencies["onnxruntime-web"];
const have = JSON.parse(fs.readFileSync(path.join(root, "node_modules", "onnxruntime-web", "package.json"))).version;
if (want !== have) throw new Error(`onnxruntime-web ${have} installed, transformers.js wants ${want}`);

fs.mkdirSync(path.join(modelDir, "onnx"), { recursive: true });
fs.copyFileSync(path.join(tjs, "transformers.min.js"), path.join(out, "transformers.min.js"));
// .js rather than .mjs: every web server (including the app's) sends .js as JavaScript.
fs.copyFileSync(path.join(ort, "ort-wasm-simd-threaded.asyncify.mjs"), path.join(out, "ort-wasm-simd-threaded.asyncify.js"));
fs.copyFileSync(path.join(ort, "ort-wasm-simd-threaded.asyncify.wasm"), path.join(out, "ort-wasm-simd-threaded.asyncify.wasm"));

const REQUIRED = ["config.json", "generation_config.json", "preprocessor_config.json", "tokenizer.json", "tokenizer_config.json",
  "onnx/encoder_model_quantized.onnx", "onnx/decoder_model_merged_quantized.onnx"];
const OPTIONAL = ["special_tokens_map.json", "added_tokens.json", "normalizer.json", "vocab.json", "merges.txt"];

async function json(url) {
  const r = await fetch(url);
  if (!r.ok) throw new Error(`${url}: HTTP ${r.status}`);
  return r.json();
}

async function tryRepo(repo) {
  const info = await json(`https://huggingface.co/api/models/${repo}`);
  const names = new Set((info.siblings || []).map(s => s.rfilename));
  const missing = REQUIRED.filter(f => !names.has(f));
  if (missing.length) { console.log(`${repo}: missing ${missing.join(", ")}`); return false; }
  const rev = info.sha;
  // Hugging Face's own SHA-256 for each large (LFS) file at this exact revision.
  const lfs = {};
  for (const dir of ["", "onnx"]) {
    const list = await json(`https://huggingface.co/api/models/${repo}/tree/${rev}${dir ? "/" + dir : ""}`);
    for (const e of list) if (e.lfs && e.lfs.oid) lfs[e.path] = e.lfs.oid;
  }
  for (const f of [...REQUIRED, ...OPTIONAL.filter(f => names.has(f))]) {
    const r = await fetch(`https://huggingface.co/${repo}/resolve/${rev}/${f}`);
    if (!r.ok) throw new Error(`${repo}/${f}: HTTP ${r.status}`);
    const buf = Buffer.from(await r.arrayBuffer());
    const sha = crypto.createHash("sha256").update(buf).digest("hex");
    if (f.endsWith(".onnx")) {
      if (!lfs[f]) throw new Error(`${f}: Hugging Face lists no SHA-256 to check it against`);
      if (lfs[f] !== sha) throw new Error(`${f}: SHA-256 mismatch (got ${sha}, Hugging Face says ${lfs[f]})`);
    }
    fs.writeFileSync(path.join(modelDir, f), buf);
    console.log(`  ${f}  ${(buf.length / 1e6).toFixed(1)} MB  sha256 ${sha}${lfs[f] ? " (verified)" : ""}`);
  }
  console.log(`Whisper tiny.en from ${repo} @ ${rev}`);
  return true;
}

let ok = false;
for (const repo of ["onnx-community/whisper-tiny.en", "Xenova/whisper-tiny.en"]) {
  try { if (await tryRepo(repo)) { ok = true; break; } } catch (e) { console.log(`${repo}: ${e.message}`); }
}
if (!ok) throw new Error("Couldn't download the Whisper model");
let total = 0;
for (const f of fs.readdirSync(out, { recursive: true })) { const p = path.join(out, f); if (fs.statSync(p).isFile()) total += fs.statSync(p).size; }
console.log(`Speech-to-text ready in www/stt (${(total / 1e6).toFixed(1)} MB), ONNX Runtime ${have}`);
