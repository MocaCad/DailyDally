// Build check: the bundled Whisper model must turn a real speech clip into the right words.
// Uses JFK's "ask not" clip (16 kHz WAV) from the transformers.js docs.
import fs from "node:fs";
import path from "node:path";
import { pipeline, env } from "@huggingface/transformers";

const root = path.resolve(import.meta.dirname, "..");
const clip = process.argv[2] || "/tmp/jfk.wav";
if (!fs.existsSync(clip)) {
  const r = await fetch("https://huggingface.co/datasets/Xenova/transformers.js-docs/resolve/main/jfk.wav");
  if (!r.ok) throw new Error("Couldn't download the test clip: HTTP " + r.status);
  fs.writeFileSync(clip, Buffer.from(await r.arrayBuffer()));
}

function readWav(buf) {
  let p = 12, fmt = null, data = null;
  while (p + 8 <= buf.length) {
    const id = buf.toString("ascii", p, p + 4), size = buf.readUInt32LE(p + 4);
    if (id === "fmt ") fmt = { channels: buf.readUInt16LE(p + 10), rate: buf.readUInt32LE(p + 12), bits: buf.readUInt16LE(p + 22) };
    if (id === "data") data = buf.subarray(p + 8, p + 8 + size);
    p += 8 + size + (size & 1);
  }
  if (!fmt || !data || fmt.bits !== 16) throw new Error("Expected a 16-bit WAV");
  const n = data.length / 2 / fmt.channels, out = new Float32Array(n);
  for (let i = 0; i < n; i++) { let s = 0; for (let c = 0; c < fmt.channels; c++) s += data.readInt16LE((i * fmt.channels + c) * 2); out[i] = s / fmt.channels / 32768; }
  if (fmt.rate === 16000) return out;
  // Resample to the 16 kHz Whisper expects (linear; the app does this with OfflineAudioContext).
  const m = Math.floor(n * 16000 / fmt.rate), res = new Float32Array(m), k = fmt.rate / 16000;
  for (let i = 0; i < m; i++) { const x = i * k, j = Math.floor(x), f = x - j; res[i] = out[j] * (1 - f) + (out[Math.min(j + 1, n - 1)] || 0) * f; }
  return res;
}

env.allowRemoteModels = false;
env.localModelPath = path.join(root, "www", "stt", "models") + path.sep;
const t0 = Date.now();
const asr = await pipeline("automatic-speech-recognition", "whisper-tiny.en", { dtype: "q8", local_files_only: true });
const t1 = Date.now();
const { text } = await asr(readWav(fs.readFileSync(clip)));
console.log(`Loaded in ${t1 - t0} ms, transcribed in ${Date.now() - t1} ms: ${text.trim()}`);
if (!/ask not what your country can do for you/i.test(text)) throw new Error("Wrong transcription");
console.log("Speech-to-text works (Node)");
