#!/usr/bin/env node
/*
 * Renders every branding image from the HTML sources in ./src.
 *
 *   node render.js            render everything
 *   node render.js header     render only outputs whose path contains "header"
 *   node render.js sprites    render a preview sheet of every sprite to build/
 *
 * Needs Playwright with Chromium: npm install && npx playwright install chromium
 */
const path = require('path');
const fs = require('fs');
const { chromium } = require('playwright');

const ROOT = __dirname;
const REPO = path.resolve(ROOT, '..');

const headers = [
  ['about', 'About', 'leaf'],
  ['features', 'Features', 'star'],
  ['how-to-cook', 'How to cook', 'fire'],
  ['soils', 'Soils', 'shovel'],
  ['dishes', 'Dishes', 'roast'],
  ['installation', 'Installation', 'arrow'],
  ['compatibility', 'Compatibility', 'puzzle'],
  ['modpacks', 'For modpacks', 'scroll'],
  ['faq', 'FAQ', 'question'],
  ['building', 'Building from source', 'hammer'],
  ['support', 'Support', 'bubble'],
];

const badges = [
  ['curseforge', 'platform', { platform: 'curseforge' }],
  ['github', 'platform', { platform: 'github' }],
  ['fabric', 'loader', { loader: 'fabric' }],
  ['forge', 'loader', { loader: 'forge' }],
  ['neoforge', 'loader', { loader: 'neoforge' }],
  ['requires-farmers-delight', 'requires', { name: "Farmer's Delight" }],
  ['minecraft', 'minecraft', { versions: '1.20.1 · 1.21.1 · 26.x' }],
];

// Every item gets a 64 px icon for the tables in the README and on the CurseForge page, straight from its in-game texture.
const TEXTURES = path.join(REPO, 'common/src/main/resources/assets/buried_delight/textures');
const items = fs.readdirSync(path.join(TEXTURES, 'item'))
  .filter((f) => f.endsWith('.png'))
  .map((f) => f.slice(0, -4));
const soils = ['dirt', 'mud', 'sand', 'moss'];

const jobs = [
  { page: 'icon.html', query: { scale: 16 }, out: 'icon.png' },
  { page: 'icon.html', query: { scale: 8 }, out: '../common/src/main/resources/buried_delight.png' },
  { page: 'logo.html', out: 'logo.png' },
  { page: 'banner.html', out: 'banner.png' },
  { page: 'how-to-cook.html', out: 'how-to-cook.png' },
  { page: 'steam.html', out: 'steam.png' },
  { page: 'soils.html', out: 'soils.png' },
  { page: 'footer.html', out: 'footer.png' },
  ...headers.map(([file, title, icon]) => ({ page: 'header.html', query: { title, icon }, out: `headers/${file}.png` })),
  ...badges.map(([file, kind, q]) => ({ page: 'badge.html', query: { kind, ...q }, out: `badges/${file}.png` })),
  ...items.map((item) => ({ page: 'item.html', query: { texture: 'item/' + item }, out: `items/${item}.png` })),
  ...soils.map((soil) => ({ page: 'item.html', query: { soil }, out: `soils/${soil}.png` })),
];

(async () => {
  const filter = process.argv[2];
  const todo = filter === 'sprites'
    ? [{ page: 'sprites.html', out: 'build/sprites.png' }]
    : jobs.filter((j) => !filter || j.out.includes(filter));
  // File access lets the pages read the mod's own textures from common/.
  const browser = await chromium.launch({ args: ['--allow-file-access-from-files'] });
  const page = await browser.newPage({ viewport: { width: 2000, height: 1200 }, deviceScaleFactor: 1 });
  let failed = false;
  page.on('pageerror', (e) => { failed = true; console.error('page error:', e.message); });
  page.on('console', (m) => { if (m.type() === 'error') { failed = true; console.error('console:', m.text()); } });
  for (const job of todo) {
    const url = new URL('file://' + path.join(ROOT, 'src', job.page));
    for (const [k, v] of Object.entries(job.query || {})) url.searchParams.set(k, v);
    await page.goto(url.href);
    await page.waitForSelector('body[data-ready="1"]', { timeout: 15000 });
    const out = path.resolve(ROOT, job.out);
    fs.mkdirSync(path.dirname(out), { recursive: true });
    await page.locator('#art').screenshot({ path: out, omitBackground: true });
    console.log('rendered', path.relative(REPO, out));
  }
  await browser.close();
  if (failed) process.exit(1);
})().catch((e) => {
  console.error(e);
  process.exit(1);
});
