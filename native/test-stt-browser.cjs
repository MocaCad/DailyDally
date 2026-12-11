// Build check in a real Chromium (the engine inside Android's WebView): the app's own code must
// 1) transcribe a WAV clip with the bundled Whisper, and 2) record from a microphone, then type the words
// into the "Say it out loud" box. Chromium's fake microphone plays the same clip.
const { chromium } = require("playwright");
const URL = process.argv[2] || "http://localhost:8123/index.html";
const CLIP = process.argv[3] || "/tmp/jfk.wav";
const WANT = /ask not what your country can do for you/i;
(async () => {
  const browser = await chromium.launch({ args: ["--use-fake-ui-for-media-stream", "--use-fake-device-for-media-stream", "--use-file-for-fake-audio-capture=" + CLIP] });
  const ctx = await browser.newContext({ permissions: ["microphone"] });
  await ctx.addInitScript(() => {
    if (window.top !== window) return;
    localStorage.setItem("syed-roadmap-v1", JSON.stringify({ done: {}, check: {}, bonus: {}, say: {}, start: "2026-11-30", pFrom: "", pTo: "", days: [1, 3, 6], log: "", chat: [], v: 3, setup: true, name: "Test" }));
  });
  const page = await ctx.newPage();
  page.on("console", m => { if (m.type() === "error") console.log("console error:", m.text()); });
  page.on("pageerror", e => console.log("page error:", e.message));
  await page.goto(URL);
  await page.waitForTimeout(1500);

  // 1) the engine on its own
  const r1 = await page.evaluate(async () => {
    if (!(await STT.available())) return { err: "the app says speech-to-text isn't available" };
    const blob = await (await fetch("_t/jfk.wav")).blob();
    const t0 = Date.now();
    try { const text = await STT.text(blob); return { text, ms: Date.now() - t0 }; } catch (e) { return { err: e.message }; }
  });
  console.log("Engine:", JSON.stringify(r1));
  if (!r1.text || !WANT.test(r1.text)) throw new Error("The engine didn't transcribe the clip");

  // 2) the full mic flow in a lesson: record ~12 s, stop, wait for the words
  await page.evaluate(() => { try { localStorage.setItem(KEY + "-sttBroken", JSON.stringify({ t: Date.now(), why: "test" })); } catch (e) {} startLesson(ALL[0]); LV.step = 3; renderStep(); });
  await page.waitForFunction(() => { const s = document.querySelector("#micState"); return s && !/Getting the mic ready/.test(s.textContent); }, null, { timeout: 30000 });
  console.log("Mic says:", await page.textContent("#micState"));
  await page.click("#micBtn");
  await page.waitForTimeout(12500);
  await page.click("#micBtn");
  await page.waitForFunction(() => /^Done|couldn't|Couldn't|didn't hear/.test(document.querySelector("#micState").textContent), null, { timeout: 180000 });
  const state = await page.textContent("#micState"), said = await page.inputValue("#sayTxt");
  console.log("After recording:", state, "|", said);
  if (!WANT.test(said)) throw new Error("The mic flow didn't type the words");
  console.log("Speech-to-text works (Chromium)");
  await browser.close();
})().catch(e => { console.error(e); process.exit(1); });
