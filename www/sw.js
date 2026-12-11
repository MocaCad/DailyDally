// DailyDally 98 offline support (website and installed web app).
// Network first, so updates show up straight away; the cache is the fallback when offline.
// Also caches Python (Pyodide) from the CDN, so the Notebook works offline after the first run.
const C="dailydally-98-v2";
const FILES=["./","index.html","manifest.webmanifest","icon-192.png","icon-512.png","icon-maskable-512.png","fonts/inter.woff2","fonts/pixelify.woff2"];
self.addEventListener("install",e=>{e.waitUntil(caches.open(C).then(c=>c.addAll(FILES)));self.skipWaiting()});
self.addEventListener("activate",e=>{e.waitUntil(caches.keys().then(ks=>Promise.all(ks.filter(k=>k!==C).map(k=>caches.delete(k)))));self.clients.claim()});
self.addEventListener("fetch",e=>{if(e.request.method!=="GET")return;const u=new URL(e.request.url);
  const mine=u.origin===location.origin,py=u.href.startsWith("https://cdn.jsdelivr.net/pyodide/");
  if(!mine&&!py)return; // GitHub, quizzes and videos always go straight to the network
  // Inside the Android app, Python and speech-to-text are already on the tablet: don't store a second copy.
  if(mine&&location.hostname==="localhost"&&/\/(stt|pyodide)\//.test(u.pathname))return;
  e.respondWith(fetch(e.request).then(r=>{if(r.ok){const cp=r.clone();caches.open(C).then(c=>c.put(e.request,cp))}return r})
    .catch(()=>caches.match(e.request).then(r=>r||(mine?caches.match("index.html"):Response.error()))))});
