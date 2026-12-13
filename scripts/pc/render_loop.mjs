// Terra PC loop renderer. Renders a seamless loop from the live engine, frame by frame.
// The globe completes exactly one full rotation per loop, so the loop seam is invisible.
// Usage: node render_loop.mjs   (env overrides: FPS, DUR, W, H, CHROME)
import fs from 'fs';
import puppeteer from 'puppeteer-core';

const FPS = parseInt(process.env.FPS || '30', 10);
const DUR = parseInt(process.env.DUR || '120', 10);
const W = parseInt(process.env.W || '1920', 10);
const H = parseInt(process.env.H || '1080', 10);
const FRAMES = FPS * DUR;
const STEP_MS = 1000 / FPS;
const ROTSPD = (2 * Math.PI / DUR).toFixed(7); // one full turn per loop
const OUTDIR = 'frames';

fs.rmSync(OUTDIR, { recursive: true, force: true });
fs.mkdirSync(OUTDIR, { recursive: true });

const candidates = [process.env.CHROME,
  'C:/Program Files/Google/Chrome/Application/chrome.exe',
  'C:/Program Files (x86)/Google/Chrome/Application/chrome.exe'].filter(Boolean);
const executablePath = candidates.find(p => fs.existsSync(p));
if (!executablePath) { console.error('Chrome not found. Set CHROME=path to chrome.exe'); process.exit(1); }

const browser = await puppeteer.launch({ headless: 'new', executablePath, protocolTimeout: 600000,
  args: ['--no-sandbox', '--disable-dev-shm-usage', '--use-angle=d3d11', '--window-size=' + W + ',' + H] });
const page = await browser.newPage();
await page.setViewport({ width: W, height: H, deviceScaleFactor: 1 });
await page.evaluateOnNewDocument(() => {
  const realStart = Date.now();
  window.__vt = 0; window.__rafQ = [];
  window.requestAnimationFrame = (cb) => { window.__rafQ.push(cb); return window.__rafQ.length; };
  performance.now = () => window.__vt;
  const RealDate = Date;
  window.Date = class extends RealDate {
    constructor(...a) { if (a.length === 0) { super(realStart + window.__vt); } else { super(...a); } }
    static now() { return realStart + window.__vt; }
  };
  window.__step = (stepMs) => {
    window.__vt += stepMs;
    const q = window.__rafQ; window.__rafQ = [];
    for (const cb of q) { try { cb(window.__vt); } catch (e) {} }
    return window.__rafQ.length;
  };
});
await page.goto('https://i-marx.github.io/TerraLive/demo.html?full=1&rot=1&intro=0&rotspd=' + ROTSPD + '&cb=ci' + Math.floor(Math.random() * 1e9), { waitUntil: 'domcontentloaded', timeout: 180000 });
console.log('page loaded, pumping warmup frames for texture and cloud load');
for (let w = 0; w < 240; w++) { await page.evaluate(s => window.__step(s), STEP_MS); await new Promise(r => setTimeout(r, 250)); }
console.log('warmup done, rendering ' + FRAMES + ' frames at ' + W + 'x' + H + ' ' + FPS + 'fps');
const t0 = Date.now();
for (let n = 0; n < FRAMES; n++) {
  await page.evaluate(s => window.__step(s), STEP_MS);
  const d = await page.evaluate(() => { const c = document.querySelector('canvas'); return c ? c.toDataURL('image/jpeg', 0.95) : null; });
  if (!d) throw new Error('no canvas at frame ' + n);
  fs.writeFileSync(OUTDIR + '/f' + String(n).padStart(5, '0') + '.jpg', Buffer.from(d.slice(23), 'base64'));
  if (n % 300 === 0) { const el = (Date.now() - t0) / 1000; console.log('frame ' + n + ' elapsed ' + el.toFixed(0) + 's rate ' + (n / Math.max(el, 1)).toFixed(1) + ' fps'); }
}
await browser.close();
const n = fs.readdirSync(OUTDIR).length;
console.log('frames written: ' + n + ' in ' + ((Date.now() - t0) / 1000).toFixed(0) + 's');
if (n < FRAMES) process.exit(1);
