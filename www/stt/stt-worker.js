// DailyDally's own speech-to-text. Runs OpenAI's Whisper (tiny, English) on this device with
// transformers.js and ONNX Runtime. Everything it needs is in this folder, so it works offline
// and on tablets without Google's speech service. It runs in a worker so the app stays smooth.
let asr = null, loading = null, current = 0;

async function load(base) {
  if (asr) return asr;
  if (loading) return loading;
  loading = (async () => {
    const { env, pipeline } = await import(base + "transformers.min.js");
    env.allowRemoteModels = false;
    env.allowLocalModels = true;
    // A path on this site, not a full URL: transformers.js only checks local files for plain paths.
    env.localModelPath = new URL(base).pathname + "models/";
    env.useBrowserCache = false;
    env.useWasmCache = false;
    const wasm = env.backends.onnx.wasm;
    wasm.wasmPaths = { mjs: base + "ort-wasm-simd-threaded.asyncify.js", wasm: base + "ort-wasm-simd-threaded.asyncify.wasm" };
    wasm.numThreads = 1;
    wasm.proxy = false;
    asr = await pipeline("automatic-speech-recognition", "whisper-tiny.en", {
      dtype: "q8", device: "wasm", local_files_only: true,
      progress_callback: p => postMessage({ id: current, type: "progress", status: p.status, file: p.file || "", progress: p.progress || 0 })
    });
    return asr;
  })();
  try { return await loading; } finally { loading = null; }
}

onmessage = async e => {
  const { id, cmd, base, audio } = e.data;
  current = id;
  try {
    const t0 = Date.now();
    await load(base);
    if (cmd === "load") { postMessage({ id, type: "done", text: "", ms: Date.now() - t0 }); return; }
    const t1 = Date.now();
    const long = audio.length > 16000 * 30;
    const out = await asr(audio, long ? { chunk_length_s: 30, stride_length_s: 5 } : {});
    const text = (Array.isArray(out) ? out.map(o => o.text).join(" ") : (out && out.text) || "").replace(/\s+/g, " ").trim();
    postMessage({ id, type: "done", text, loadMs: t1 - t0, ms: Date.now() - t1 });
  } catch (err) {
    postMessage({ id, type: "error", message: String((err && err.message) || err) });
  }
};
