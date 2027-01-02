/*
 * Buried Delight: a tiny pixel-art engine shared by every branding page.
 *
 * Art is drawn on small canvases (1 canvas pixel = 1 art pixel) and scaled up
 * with nearest-neighbour sampling, so every output image stays crisp.
 * Everything is deterministic: random scenery uses a seeded generator.
 */
(function (global) {
  'use strict';

  // ---------------------------------------------------------------- palette
  const C = {
    ink: '#1a0f0c',        // outlines

    // Soil, from the deepest dark to the lit top: panels, headers, the ground.
    d0: '#160c0a',
    d1: '#21130e',
    d2: '#2d1b13',
    d3: '#3a2418',
    d4: '#492e1e',
    d5: '#5c3c26',
    d6: '#735033',
    d7: '#8f6843',
    d8: '#b18557',

    // Warm greys: the fire stones.
    s0: '#181412',
    s2: '#2d2826',
    s3: '#3d3735',
    s4: '#524b48',
    s5: '#6b635e',
    s6: '#8a8179',
    s7: '#aca296',

    white: '#ffffff',
    cream: '#f6e7c6',
    creamLight: '#fffaea',
    creamDim: '#dcc595',
    creamDark: '#ab8f61',
    creamDeep: '#6f583a',

    ember: '#ee7429',
    emberLight: '#ffb15a',
    emberDark: '#b9461c',
    emberDeep: '#742612',
    flame: '#ff8a2b',
    flameHot: '#ffcb4d',
    flameCore: '#fff4c8',

    gold: '#f6c443',
    goldLight: '#fff0a0',
    goldDark: '#c2861b',

    leaf: '#5f9e37',
    leafLight: '#93cd52',
    leafPale: '#c8ea8c',
    leafDark: '#3c7429',
    leafDeep: '#234d1f',

    wood: '#9a6436',
    woodLight: '#c08550',
    woodDark: '#653a1f',
    woodDeep: '#3f2414',

    steam: '#efe4d6',
    steamDim: '#c9b3ab',
    steamDark: '#97808a',
    smoke: '#3a302f',
    smokeLight: '#5b4d4a',

    // Dusk, when dinner has to be ready.
    sky0: '#2b2147',
    sky1: '#4d2f63',
    sky2: '#8a426c',
    sky3: '#cf6358',
    sky4: '#f59b51',
    sky5: '#ffd07a',
    hill: '#4a2c4f',
    hillDark: '#35214a',
  };

  // ----------------------------------------------------------------- random
  function rng(seed) {
    let a = seed >>> 0;
    return function () {
      a = (a + 0x6d2b79f5) >>> 0;
      let t = a;
      t = Math.imul(t ^ (t >>> 15), t | 1);
      t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
      return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
    };
  }

  // ---------------------------------------------------------------- canvas
  function canvas(w, h) {
    const c = document.createElement('canvas');
    c.width = w;
    c.height = h;
    const ctx = c.getContext('2d');
    ctx.imageSmoothingEnabled = false;
    return c;
  }

  function px(ctx, x, y, color) {
    if (!color) return;
    ctx.fillStyle = color;
    ctx.fillRect(x, y, 1, 1);
  }

  function rect(ctx, x, y, w, h, color) {
    ctx.fillStyle = color;
    ctx.fillRect(x, y, w, h);
  }

  /** Nearest-neighbour upscale of an art canvas into a new canvas. */
  function scaled(src, s) {
    const c = canvas(src.width * s, src.height * s);
    const ctx = c.getContext('2d');
    ctx.imageSmoothingEnabled = false;
    ctx.drawImage(src, 0, 0, c.width, c.height);
    return c;
  }

  /** Shades a hex colour by factor `f` (below 1 darkens, above 1 lightens). */
  function shade(hex, f) {
    return '#' + [0, 2, 4].map((i) => Math.max(0, Math.min(255,
      Math.round(parseInt(hex.slice(1 + i, 3 + i), 16) * f))).toString(16).padStart(2, '0')).join('');
  }

  /** Mixes two hex colours: 0 gives `a`, 1 gives `b`. */
  function mix(a, b, t) {
    return '#' + [1, 3, 5].map((i) => Math.round(parseInt(a.slice(i, i + 2), 16) * (1 - t) + parseInt(b.slice(i, i + 2), 16) * t)
      .toString(16).padStart(2, '0')).join('');
  }

  // ------------------------------------------------------------- dithering
  const BAYER4 = [
    [0, 8, 2, 10],
    [12, 4, 14, 6],
    [3, 11, 1, 9],
    [15, 7, 13, 5],
  ];

  /** Picks between two colours using an ordered dither (t in 0..1). */
  function dither(x, y, t, a, b) {
    return (BAYER4[y & 3][x & 3] + 0.5) / 16 < t ? b : a;
  }

  /** Vertical gradient through `stops` (array of colours) with ordered dithering. */
  function vGradient(ctx, x0, y0, w, h, stops) {
    const n = stops.length - 1;
    for (let y = 0; y < h; y++) {
      const f = (y / Math.max(1, h - 1)) * n;
      const i = Math.min(n - 1, Math.floor(f));
      const t = f - i;
      for (let x = 0; x < w; x++) {
        px(ctx, x0 + x, y0 + y, dither(x0 + x, y0 + y, t, stops[i], stops[i + 1]));
      }
    }
  }

  /** Soft circular glow made of dithered rings, drawn only where `mask` allows. */
  function glow(ctx, cx, cy, radius, colors, mask, squash = 1) {
    const n = colors.length;
    for (let y = Math.floor(cy - radius); y <= cy + radius; y++) {
      for (let x = Math.floor(cx - radius); x <= cx + radius; x++) {
        if (mask && !mask(x, y)) continue;
        const d = Math.hypot(x + 0.5 - cx, (y + 0.5 - cy) / squash) / radius;
        if (d >= 1) continue;
        const f = (1 - d) * n; // 0 at the rim, n at the centre
        const i = Math.floor(f);
        const t = f - i;
        if (i === 0) {
          if ((BAYER4[y & 3][x & 3] + 0.5) / 16 < t) px(ctx, x, y, colors[0]);
        } else {
          px(ctx, x, y, dither(x, y, t, colors[i - 1], colors[Math.min(i, n - 1)]));
        }
      }
    }
  }

  // ---------------------------------------------------------------- sprites
  /**
   * A sprite from an ASCII map. `.` and space are transparent; every other
   * character is looked up in `pal`.
   */
  function sprite(rows, pal) {
    const w = rows[0].length;
    rows.forEach((r, i) => {
      if (r.length !== w) throw new Error(`sprite row ${i} is ${r.length} wide, expected ${w}`);
      [...r].forEach((ch) => {
        if (ch !== '.' && ch !== ' ' && !(ch in pal)) throw new Error(`no colour for '${ch}'`);
      });
    });
    const data = rows.map((r) => [...r].map((ch) => (ch === '.' || ch === ' ' ? null : pal[ch])));
    return { w, h: rows.length, data };
  }

  /**
   * A shaded sprite from an inside-test: pixels touching the outside on the top
   * or left get the light shade, on the bottom or right the dark shade, and a
   * one-pixel outline is added around the shape (so the sprite grows by 2).
   */
  function bevel(w, h, inside, col) {
    const ins = (x, y) => x >= 0 && y >= 0 && x < w && y < h && inside(x, y);
    const data = [];
    for (let y = -1; y <= h; y++) {
      const row = [];
      for (let x = -1; x <= w; x++) {
        let c = null;
        if (ins(x, y)) {
          if (!ins(x, y - 1) || !ins(x - 1, y)) c = col.light || col.fill;
          else if (!ins(x, y + 1) || !ins(x + 1, y)) c = col.dark || col.fill;
          else c = col.fill;
          if (col.paint) c = col.paint(x, y, c) || c;
        } else if (col.outline && (ins(x - 1, y) || ins(x + 1, y) || ins(x, y - 1) || ins(x, y + 1))) {
          c = col.outline;
        }
        row.push(c);
      }
      data.push(row);
    }
    return { w: w + 2, h: h + 2, data };
  }

  /** Shaded sprite from a mask drawn with `#` (inside) and `.` (outside). */
  function mask(rows, col) {
    const w = rows[0].length;
    return bevel(w, rows.length, (x, y) => rows[y][x] === '#', col);
  }

  /** Draws a sprite. `lean` moves its top `rows` rows that many pixels to the right, like leaves in the wind. */
  function draw(ctx, spr, x, y, opts = {}) {
    for (let j = 0; j < spr.h; j++) {
      for (let i = 0; i < spr.w; i++) {
        const c = spr.data[j][opts.flip ? spr.w - 1 - i : i];
        if (c) px(ctx, x + i + (j < opts.rows ? opts.lean : 0), y + j, opts.tint || c);
      }
    }
  }

  /** Stacks sprites into one: each part is [sprite, x, y]; later parts sit on top. */
  function compose(w, h, parts) {
    const data = Array.from({ length: h }, () => Array(w).fill(null));
    parts.forEach(([spr, ox, oy]) => spr.data.forEach((row, j) => row.forEach((c, i) => {
      const X = ox + i, Y = oy + j;
      if (c && X >= 0 && Y >= 0 && X < w && Y < h) data[Y][X] = c;
    })));
    return { w, h, data };
  }

  /** Adds a one-pixel outline around every opaque pixel (the sprite grows by 2). */
  function outline(spr, color = C.ink) {
    const at = (x, y) => (x >= 0 && y >= 0 && x < spr.w && y < spr.h ? spr.data[y][x] : null);
    const data = [];
    for (let y = -1; y <= spr.h; y++) {
      const row = [];
      for (let x = -1; x <= spr.w; x++) {
        const c = at(x, y);
        row.push(c || (at(x - 1, y) || at(x + 1, y) || at(x, y - 1) || at(x, y + 1) ? color : null));
      }
      data.push(row);
    }
    return { w: spr.w + 2, h: spr.h + 2, data };
  }

  // ------------------------------------------------------------- textures
  /** The mod's own textures, relative to the pages in branding/src. */
  const TEX = '../../common/src/main/resources/assets/buried_delight/textures/';

  /**
   * Loads one of the mod's textures (e.g. 'item/pit_roast') as a sprite.
   * Needs Chromium started with --allow-file-access-from-files (render.js does).
   */
  function texture(name) {
    return new Promise((resolve, reject) => {
      const img = new Image();
      img.onload = () => {
        const c = canvas(img.width, img.height);
        const ctx = c.getContext('2d');
        ctx.drawImage(img, 0, 0);
        const d = ctx.getImageData(0, 0, img.width, img.height).data;
        const data = [];
        for (let y = 0; y < img.height; y++) {
          const row = [];
          for (let x = 0; x < img.width; x++) {
            const i = (y * img.width + x) * 4;
            row.push(d[i + 3] < 128 ? null : '#' + [d[i], d[i + 1], d[i + 2]].map((v) => v.toString(16).padStart(2, '0')).join(''));
          }
          data.push(row);
        }
        resolve({ w: img.width, h: img.height, data });
      };
      img.onerror = () => reject(new Error('missing texture ' + name));
      img.src = TEX + name + '.png';
    });
  }

  /** Loads several textures at once: resolves to { name: sprite }. */
  function textures(names) {
    return Promise.all(names.map(texture)).then((list) => Object.fromEntries(names.map((n, i) => [n, list[i]])));
  }

  // -------------------------------------------------------- sprite library
  const S = {};

  /**
   * A sprite from an ASCII map of materials: each character names a material
   * ({ fill, light, dark }). Pixels on the top or left edge of the shape get the
   * light shade, on the bottom or right edge the dark shade, and the shape gets
   * a one-pixel outline (so the sprite grows by 2). `flat` lists characters that
   * keep their fill colour wherever they are (for hand-placed details).
   */
  function shaded(rows, mats, opts = {}) {
    const h = rows.length, w = rows[0].length;
    rows.forEach((r, i) => { if (r.length !== w) throw new Error(`row ${i} is ${r.length} wide, expected ${w}`); });
    const at = (x, y) => (x >= 0 && y >= 0 && x < w && y < h && rows[y][x] !== '.' ? rows[y][x] : null);
    const flat = opts.flat || '';
    const data = [];
    for (let y = -1; y <= h; y++) {
      const row = [];
      for (let x = -1; x <= w; x++) {
        const ch = at(x, y);
        let c = null;
        if (ch) {
          const m = mats[ch];
          if (!m) throw new Error(`no material for '${ch}'`);
          if (flat.includes(ch)) c = m.fill;
          else if (!at(x, y - 1) || !at(x - 1, y)) c = m.light || m.fill;
          else if (!at(x, y + 1) || !at(x + 1, y)) c = m.dark || m.fill;
          else c = m.fill;
        } else if (at(x - 1, y) || at(x + 1, y) || at(x, y - 1) || at(x, y + 1)) {
          c = opts.outline === undefined ? C.ink : opts.outline;
        }
        row.push(c);
      }
      data.push(row);
    }
    return { w: w + 2, h: h + 2, data };
  }

  // ------------------------------------------------------- lit 3D shapes
  /*
   * For the mod icon: each part is a rounded solid seen from above (spheres,
   * rods, bevelled plates). Where parts overlap, the one standing taller wins;
   * each pixel is lit from the top left and takes its colour from its
   * material's ramp.
   */

  /** Height and surface normal of a sphere at point (X, Y), or null outside it. */
  function dome(X, Y, cx, cy, r) {
    const dx = X - cx, dy = Y - cy, d2 = dx * dx + dy * dy;
    if (d2 > r * r) return null;
    const z = Math.sqrt(r * r - d2);
    return { z, nx: dx / r, ny: dy / r, nz: z / r };
  }

  /** The point of segment a-b nearest to (X, Y), and how far along it lies (0..1). */
  function nearest(X, Y, ax, ay, bx, by) {
    const dx = bx - ax, dy = by - ay;
    const t = Math.max(0, Math.min(1, ((X - ax) * dx + (Y - ay) * dy) / (dx * dx + dy * dy || 1)));
    return [ax + t * dx, ay + t * dy, t];
  }

  /** A rod from a to b; with `square`, its ends are cut off flat instead of rounded. */
  function rod(ax, ay, bx, by, r, square = false) {
    return (X, Y) => {
      const [cx, cy, t] = nearest(X, Y, ax, ay, bx, by);
      if (square && (t <= 0 || t >= 1)) return null;
      return dome(X, Y, cx, cy, r);
    };
  }

  /** A flat plate with bevelled edges, shaped by a signed distance (negative inside). */
  function plate(sdf, bevel, height) {
    return (X, Y) => {
      const d = -sdf(X, Y);
      if (d < 0) return null;
      const e = 0.05;
      const gx = (sdf(X + e, Y) - sdf(X - e, Y)) / (2 * e), gy = (sdf(X, Y + e) - sdf(X, Y - e)) / (2 * e);
      const k = Math.max(0, 1 - d / bevel); // 1 at the very edge, 0 once past the bevel
      const nx = gx * k, ny = gy * k, nz = 1 - k * 0.35, m = Math.hypot(nx, ny, nz);
      return { z: height * Math.min(1, d / bevel + 0.3), nx: nx / m, ny: ny / m, nz: nz / m };
    };
  }

  // Light from the top left, a little in front.
  const SUN = (() => { const v = [-0.62, -0.72, 0.78], m = Math.hypot(...v); return v.map((k) => k / m); })();

  // Colour ramps, brightest first: [lowest brightness for this colour, colour].
  const RAMPS = {
    roast: [[0.95, '#ffe2a6'], [0.8, '#f0b45f'], [0.5, '#d48a3c'], [0.15, '#ad6227'], [-0.25, '#7e401a'], [-9, '#542711']],
    leaf: [[0.86, C.leafPale], [0.58, C.leafLight], [0.2, C.leaf], [-0.25, C.leafDark], [-9, C.leafDeep]],
    stone: [[0.9, C.s7], [0.62, C.s6], [0.25, C.s5], [-0.2, C.s4], [-9, C.s3]],
    cream: [[0.85, C.white], [0.5, C.creamLight], [0.1, C.cream], [-0.3, C.creamDim], [-9, C.creamDark]],
  };

  /**
   * Renders parts ({ mat, z, group, at, paint? }) into a w×h sprite. `at(X, Y)`
   * gives a part's height and normal there; `z` raises the whole part; `paint`
   * can shift the ramp step (or return a colour) per pixel. A part tucked under
   * another is shaded where they meet. Returns the sprite, plus `cell` (what is
   * on top at each pixel) for touching up.
   */
  function solids(W, H, parts) {
    const cell = Array.from({ length: H }, () => Array(W).fill(null));
    for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
      let top = null;
      parts.forEach((p) => {
        const h = p.at(x + 0.5, y + 0.5);
        if (h && (!top || h.z + (p.z || 0) > top.z)) top = { ...h, z: h.z + (p.z || 0), p };
      });
      if (!top) continue;
      const ramp = RAMPS[top.p.mat];
      const b = top.nx * SUN[0] + top.ny * SUN[1] + top.nz * SUN[2];
      let k = ramp.findIndex(([min]) => b >= min);
      if (top.p.paint) k = top.p.paint(x, y, k, ramp) ?? k;
      cell[y][x] = { k, z: top.z, mat: top.p.mat, group: top.p.group };
    }
    const data = cell.map((row, y) => row.map((c, x) => {
      if (!c) return null;
      if (typeof c.k === 'string') return c.k;
      const over = (dx, dy) => { const n = cell[y + dy] && cell[y + dy][x + dx]; return n && n.group !== c.group && n.z > c.z + 0.3; };
      const ramp = RAMPS[c.mat];
      const k = c.k + (over(-1, 0) || over(0, -1) ? 2 : over(1, 0) || over(0, 1) ? 1 : 0);
      return ramp[Math.min(ramp.length - 1, k)][1];
    }));
    return { w: W, h: H, data, cell };
  }

  /**
   * The mod icon's picture, laid out on its 32×32 grid (outlined, so 34×34:
   * draw it at -1, -1): a roast on glowing stones, with a leaf over its shoulder.
   */
  S.buriedRoast = (lift = 0) => {
    const parts = [];
    // The roast and the leaf on it can be lifted off the stones, as if it were breathing.
    const up = (at) => (X, Y) => at(X, Y + lift);
    // Fire stones, with the glow showing between them.
    [[5.4, 26.6, 3.3], [11.6, 27.4, 3.5], [18.4, 27.5, 3.6], [25.2, 26.7, 3.4]].forEach(([x, y, r], i) =>
      parts.push({ mat: 'stone', group: 'stone' + i, z: 1, at: (X, Y) => dome(X, Y, x, y, r) }));
    // The leaf it lies on, drooping over the stones on both sides.
    const mat = (X, Y) => {
      const u = (X - 16) / 12.6, v = (Y - 21.4 - 2.2 * u * u) / 3.2;
      if (u * u + v * v > 1) return null;
      return { z: 4, nx: u * 0.45, ny: v * 0.6, nz: 0.8 };
    };
    parts.push({ mat: 'leaf', group: 'mat', at: mat, paint: (x, y, k, ramp) => ((x + (x < 16 ? -y : y)) % 5 === 0 ? Math.min(ramp.length - 1, k + 1) : k) });
    // The roast: a plump body and two drumsticks with their bones sticking out.
    const body = (X, Y) => {
      const nx = (X - 15.6) / 8.6, ny = (Y - 15.4) / 6.4, d = nx * nx + ny * ny;
      return d > 1 ? null : { z: 6 + 5 * Math.sqrt(1 - d), nx, ny, nz: Math.sqrt(1 - d) };
    };
    parts.push({ mat: 'roast', group: 'body', at: up(body) });
    parts.push({ mat: 'roast', group: 'leg', z: 9, at: up((X, Y) => dome(X, Y, 20.8, 17.8, 4.1)) });
    parts.push({ mat: 'cream', group: 'bone', z: 8, at: up(rod(23.5, 16.2, 27.2, 13.2, 1.15)) });
    [[27.4, 11.9], [28.4, 13.6]].forEach(([x, y]) => parts.push({ mat: 'cream', group: 'bone', z: 8.4, at: up((X, Y) => dome(X, Y, x, y, 1.45)) }));
    // A leaf laid over the top left, half tucked in: this is about to be buried.
    parts.push({ mat: 'leaf', group: 'wrap', z: 14, at: up((X, Y) => {
      const u = (X - 10.2) * 0.8 + (Y - 11.8) * -0.6, v = (X - 10.2) * 0.6 + (Y - 11.8) * 0.8;
      const e = (u / 6.6) ** 2 + (v / (3.7 - 0.12 * u)) ** 2;
      if (e > 1) return null;
      const m = Math.hypot(u / 9, v / 4, 0.85);
      return { z: 1, nx: (u / 9 * 0.8 + v / 4 * 0.6) / m, ny: (u / 9 * -0.6 + v / 4 * 0.8) / m, nz: 0.85 / m, v };
    }), paint: (x, y, k, ramp) => {
      const Y = y + lift + 0.5, u = (x + 0.5 - 10.2) * 0.8 - (Y - 11.8) * 0.6, v = (x + 0.5 - 10.2) * 0.6 + (Y - 11.8) * 0.8;
      if (Math.abs(v) < 0.55) return ramp.length - 2;
      return Math.round(u + Math.abs(v)) % 3 === 0 ? Math.min(ramp.length - 1, k + 1) : k;
    } });
    return outline(solids(32, 32, parts));
  };

  /** A shovel, blade down. */
  S.shovel = () => shaded([
    '.www.',
    '..w..',
    '..w..',
    '..w..',
    '..w..',
    '..w..',
    '..w..',
    '.sss.',
    'sssss',
    'sssss',
    '.sss.',
    '..s..',
  ], { w: { fill: C.wood, light: C.woodLight, dark: C.woodDark }, s: { fill: C.s6, light: C.s7, dark: C.s4 } });

  /** A small roast on a leaf, for places where the item texture is too big. */
  S.roast = () => sprite([
    '....oooooo....',
    '...ohhhaaaoo..',
    '..ohhaaaaaabo.',
    '.ohaaaaaabbbo.',
    '.oaaaaaabbbco.',
    'olllaabbbblllo',
    '.olgLlllLlgdo.',
    '..ooddggddoo..',
    '....oooooo....',
  ], { o: C.ink, h: '#f0b45f', a: '#d48a3c', b: '#ad6227', c: '#7e401a', l: C.leafLight, L: C.leafPale, g: C.leaf, d: C.leafDark });

  /** A leaf with its midrib. */
  S.leaf = () => shaded([
    '........###.',
    '.....######.',
    '...#######v.',
    '..######vv#.',
    '.#####vv###.',
    '.####v#####.',
    '.##vv#####..',
    '.#v######...',
    '.v######....',
    'v.####......',
  ], { '#': { fill: C.leaf, light: C.leafLight, dark: C.leafDark }, v: { fill: C.leafDark } }, { flat: 'v' });

  /** A block of ground, seen from the front: soil, with turf on top for dirt. */
  S.block = (kind = 'dirt', n = 12) => bevel(n, n, () => true, {
    fill: C.d5, outline: C.ink,
    paint: (x, y) => (kind === 'dirt' && y < 3 ? turf(x, y) : shade(soil(kind, x + 3, y + 5), x === 0 || y === 0 ? 1.18 : x === n - 1 || y === n - 1 ? 0.8 : 1)),
  });

  /** A clock, for waiting. `past` is how far (0..1) the long hand is on its way round. */
  S.clock = (past = 0) => bevel(12, 12, (x, y) => Math.hypot(x - 5.5, y - 5.5) <= 6, {
    fill: C.cream, light: C.goldLight, dark: C.goldDark, outline: C.ink,
    paint: (x, y, col) => {
      const turned = Math.floor(past * 12) * Math.PI / 6;
      const long = [0, 1, 2, 3].some((r) => x === 5 + Math.round(r * Math.sin(turned)) && y === 5 - Math.round(r * Math.cos(turned)));
      if (long || (y === 5 && x >= 5 && x <= 8)) return C.ink;
      return col === C.cream && [[5, 1], [10, 5], [5, 10], [1, 5]].some(([a, b]) => a === x && b === y) ? C.creamDark : null;
    },
  });

  /** Vegetables still in the ground: the leaves stand 5 pixels above the turf. */
  const LEAFY = { g: C.leaf, l: C.leafLight, d: C.leafDark, o: C.ink };
  S.carrot = () => sprite([
    '..l..l.',
    'l.g.g..',
    '.gdgg.l',
    '..gdgg.',
    '..dgd..',
    '.ohhco.',
    '.ohcco.',
    '.ohcdo.',
    '..occo.',
    '..ocdo.',
    '...oo..',
  ], { ...LEAFY, h: C.emberLight, c: C.ember, d: C.leafDark });
  S.beetroot = () => sprite([
    '.l...l.',
    'gl.r.gl',
    '.grrgg.',
    '..grg..',
    '...r...',
    '.ooroo.',
    'ohbbbbo',
    'obbbbdo',
    'obbbddo',
    '.obddo.',
    '..odo..',
    '...o...',
  ], { ...LEAFY, r: '#a8324f', h: '#d2607c', b: '#8f2440', d: '#651730' });

  /** A flame, licking up in four steps. */
  const FIRE = [[
    '.....a.....',
    '....aba....',
    '.a..abba...',
    'aba.abcba..',
    'abbaabccba.',
    '.abbccdccba',
    'abccddddcba',
    'abcddwwddcb',
    '.bcdwwwwdcb',
    '..bcdwwdcb.',
    '...bccccb..',
  ], [
    '...........',
    '.....aa....',
    '....abba...',
    '.a..abcba..',
    'abaaabccba.',
    'abbbccdccba',
    'abccddddcba',
    'abcddwwwdcb',
    '.bcdwwwwdcb',
    '..bcddwdcb.',
    '...bccccb..',
  ], [
    '....a......',
    '....ba.....',
    '....bba..a.',
    '.a.abcbaaba',
    'abaabccbbba',
    'abbbccdccba',
    'abccddddcba',
    'abcddwwddcb',
    '.bcdwwwwdcb',
    '..bcdwwdcb.',
    '...bccccb..',
  ], [
    '...........',
    '.a...a.....',
    'aba.aba....',
    'abb.abba...',
    'abbaabcba..',
    '.abbccdccb.',
    'abccddddcba',
    'abcdwwwddcb',
    '.bcdwwwwdcb',
    '..bcdwddcb.',
    '...bccccb..',
  ]];
  S.fire = () => sprite(FIRE[Math.floor(clock.at / 3) % 4], { a: C.emberDark, b: C.ember, c: C.flame, d: C.flameHot, w: C.flameCore });

  // -------------------------------------------------------------- ground
  /** Fixed noise for a spot on the grid, 0..1. */
  function noise(x, y, seed = 0) {
    let n = Math.imul(x, 374761393) + Math.imul(y, 668265263) + Math.imul(seed, 1274126177);
    n = Math.imul(n ^ (n >>> 13), 1274126177);
    return ((n ^ (n >>> 16)) >>> 0) / 4294967296;
  }

  const SOILS = {
    dirt: { cols: ['#7c5233', '#6a4429', '#8f6240', '#573620'], stripe: 1 },
    mud: { cols: ['#4f484f', '#443d45', '#5d555b', '#37313a'], stripe: 3 },
    sand: { cols: ['#e6d094', '#dcc383', '#f1dfab', '#c9ac6b'], stripe: 4 },
    moss: { cols: ['#61782d', '#536a26', '#769237', '#43571f'], stripe: 1 },
    clay: { cols: ['#a1a7b2', '#949aa6', '#b0b5bf', '#868c98'], stripe: 5 },
    soul: { cols: ['#514036', '#45362d', '#5f4c41', '#362a23'], stripe: 2 },
    snow: { cols: ['#eef6f8', '#dfeaf0', '#ffffff', '#c9dbe6'], stripe: 3 },
  };

  /** The colour of one pixel of a soil: 'dirt', 'mud', 'sand', 'moss', 'clay', 'soul' or 'snow'. */
  function soil(kind, x, y) {
    const { cols, stripe } = SOILS[kind];
    const n = noise(Math.floor(x / stripe), y, kind.length + kind.charCodeAt(0));
    return n < 0.5 ? cols[0] : n < 0.74 ? cols[1] : n < 0.92 ? cols[2] : cols[3];
  }

  /** Turf: y counts down from the top of the grass, three rows deep. `windy` blades light up in a breeze. */
  function turf(x, y, windy = false) {
    if (y <= 0) return noise(x, 1, 5) < (windy ? 0.7 : 0.35) ? C.leafPale : C.leafLight;
    if (y === 1) return noise(x, 2, 5) < (windy ? 0.75 : 0.4) ? C.leafLight : C.leaf;
    return noise(x, 3, 5) < 0.55 ? C.leafDark : soil('dirt', x, y);
  }

  /**
   * Steam above a pit, as tall as `h`, rising from (x, y): 'wisps' while it
   * cooks, a 'column' when it is ready, 'smoke' once it burns, 'flakes' of snow
   * without fire, and a 'whiff' now and then above food that is out in the open. `lag` (up to 0.15) lets
   * wisps next to each other rise at their own pace.
   */
  function steam(ctx, x, y, h, kind, inside = () => true, lag = 0) {
    const put = (X, Y, col) => { if (inside(X, Y)) px(ctx, X, Y, col); };
    if (kind === 'wisps' || kind === 'whiff') {
      // They curl up into the air. One that is gone at the top starts again below, out of sight.
      // A whiff comes and goes: there is nothing to see of it on the first frame.
      const way = 1.4, t = loop() + lag * Math.sin(2 * Math.PI * loop()), up = t * way, moved = kind === 'whiff' ? [t * 2.1 - 1.05] : [up, up - way];
      [[-3, 0.1, 0.42], [2, 0.38, 0.8], [-1, 0.66, 1]].forEach(([dx, from, to], i) => moved.forEach((by) => {
        for (let j = Math.max(0, Math.round(h * (from + by))); j < Math.min(1, to + by) * h; j++) {
          const curl = Math.round(Math.sin(j * 0.75 + i * 2 - 2 * Math.PI * t) * 1.2);
          put(x + dx + curl, y - j, j > h * 0.7 ? C.steamDark : C.steamDim);
        }
      }));
      return;
    }
    if (kind === 'flakes') {
      [[-3, 0.1], [2, 0.3], [-1, 0.52], [3, 0.7], [0, 0.88]].forEach(([dx, from]) => {
        const t = (loop() + from) % 1;
        put(x + dx + Math.round(Math.sin(2 * Math.PI * t) * 1.2), y - Math.round(t * h), C.white);
      });
      return;
    }
    const cols = kind === 'smoke' ? [C.smokeLight, C.smoke, C.ink] : [C.white, C.steam, C.steamDim];
    // Puffs that grow and lean over as they rise. Three times per 24 frames each one takes over the place of the next.
    const places = [];
    for (let j = 0; j < h;) {
      const r = 1.6 + 2.6 * Math.min(1, j / h + 0.15);
      places.push([j, r]);
      j += r * 1.05;
    }
    const part = clock.at / 8 % 1, last = places.length - 1;
    const puffs = places.map(([j, r], i) => {
      const [next, wide] = places[i + 1] || [j + r, r], up = j + (next - j) * part, t = up / h;
      const drift = 1.4 * t * (sway(1, -up * 0.03) - sway(0, -up * 0.03)); // the whole column waves about
      return [x + 0.5 + Math.sin((i + part) * 1.9) * (0.7 + t * 1.8) + t * 1.5 + drift, y - up, i === last ? r * (1 - part) : r + (wide - r) * part];
    });
    if (part) puffs.push([x + 0.5 + Math.sin((part - 1) * 1.9) * 0.7, y + 1 - part, places[0][1] * part]);
    const at = (X, Y) => puffs.some(([a, b, r]) => Math.hypot(X + 0.5 - a, Y + 0.5 - b) <= r);
    for (let Y = Math.floor(y - h - 5); Y <= y; Y++) for (let X = x - 9; X <= x + 11; X++) {
      if (!at(X, Y)) continue;
      const fade = (y - Y) / h;
      if (fade > 0.75 && noise(X, Y, 3) < (fade - 0.75) * 2.4) continue;
      put(X, Y, !at(X - 1, Y) || !at(X, Y - 1) ? cols[0] : !at(X + 1, Y) || !at(X, Y + 1) ? cols[2] : cols[1]);
    }
  }

  /**
   * A cooking pit cut open, in a w×h window whose top left corner is (x, y).
   * `o`: ground (height of the sky), hole {x, w, h} within the window,
   * soil (what its walls and cover are), stones ('cold' | 'hot'), food (sprite),
   * leaves, cover, steam. `foodDrop` and `leafDrop` say how far those two still are from their place.
   */
  function pit(ctx, x, y, w, h, o) {
    const g = o.ground, hole = o.hole, kind = o.soil || 'dirt', wall = o.wall ?? 3;
    const inWin = (X, Y) => X >= x && Y >= y && X < x + w && Y < y + h;
    vGradient(ctx, x, y, w, g, [C.sky1, C.sky2, C.sky3, C.sky4]);
    const hot = o.stones === 'hot';
    const cx = hole.x + hole.w / 2, bottom = g + hole.h;
    for (let j = g; j < h; j++) for (let i = 0; i < w; i++) {
      const inHole = i >= hole.x && i < hole.x + hole.w && j < bottom;
      let col;
      if (inHole) {
        col = j === g || i === hole.x ? C.d1 : C.d2;
      } else {
        const near = i >= hole.x - wall && i < hole.x + hole.w + wall && j < bottom;
        col = near && kind !== 'dirt' ? soil(kind, i, j) : j - g < 3 ? turf(i, j - g) : soil('dirt', i, j);
        // Darker the deeper, except where the stones light it up.
        const d = Math.hypot(i + 0.5 - cx, (j + 0.5 - bottom + 2) * 1.1);
        const lit = hot ? Math.max(0, 1 - d / (hole.w * 1.05)) : 0;
        col = shade(col, Math.max(0.62, 1 - (j - g) * 0.022) + lit * 0.42);
      }
      px(ctx, x + i, y + j, col);
    }
    // A lip of ink round the hole.
    for (let j = g; j < bottom; j++) { px(ctx, x + hole.x - 1, y + j, C.ink); px(ctx, x + hole.x + hole.w, y + j, C.ink); }
    for (let i = hole.x; i < hole.x + hole.w; i++) px(ctx, x + i, y + bottom, C.ink);
    if (o.stones) {
      for (let i = 0; i < hole.w; i++) for (let j = 0; j < 4; j++) {
        const gap = (i + (j < 2 ? 0 : 2)) % 5 === 4 || (j === 1 && noise(i, 7) < 0.4);
        const base = hot ? (gap ? (j < 2 ? C.flameHot : C.flame) : j === 0 ? C.emberLight : (i + j) % 3 ? C.emberDark : C.ember)
          : (gap ? C.s2 : j === 0 ? C.s6 : (i + j) % 3 ? C.s4 : C.s5);
        if (j === 0 && gap) continue;
        px(ctx, x + hole.x + i, y + bottom - 4 + j, hot ? coal(base, x + i, j) : base);
      }
      if (hot) glow(ctx, x + cx, y + bottom - 4, hole.w * 0.62 + 0.7 * flicker(), [C.emberDeep, C.emberDark], (X, Y) => X >= x + hole.x && X < x + hole.x + hole.w && Y >= y + g + (o.cover ? 5 : 1) && Y < y + bottom - 4);
    }
    if (o.food) draw(ctx, o.food, x + Math.round(cx - o.food.w / 2), y + bottom - 3 - o.food.h + (o.foodDrop || 0));
    if (o.leaves) {
      const top = o.cover ? g + 5 : bottom - 4 - (o.foodHeight || 9);
      for (let i = 0; i < hole.w; i++) for (let j = 0; j < 4; j++) {
        const sag = i < 2 || i > hole.w - 3 ? 1 : 0;
        const col = j === 3 ? ((i % 4 === 1) ? C.leafDark : null) : (i + j * 2) % 6 === 0 ? C.leafDark : j === 0 ? C.leafLight : (i - j) % 4 === 0 ? C.leafLight : C.leaf;
        const Y = y + top + j + sag + (o.leafDrop || 0);
        if (col) px(ctx, x + hole.x + i, Y, col);
      }
    }
    if (o.cover) {
      for (let i = 0; i < hole.w; i++) for (let j = 0; j < 5; j++) {
        const X = hole.x + i, col = kind === 'dirt' ? soil('dirt', X, g + j) : soil(kind, X + 2, g + j);
        px(ctx, x + X, y + g + j, j === 0 ? shade(col, 1.25) : j === 4 ? shade(col, 0.72) : col);
      }
    }
    if (o.steam) steam(ctx, x + Math.round(cx), y + g - 1, o.steamHeight || g - 1, o.steam, inWin, o.steamLag);
  }

  // Four-pointed twinkle star, gold.
  S.star = () => mask([
    '....#....',
    '....#....',
    '...###...',
    '..#####..',
    '#########',
    '..#####..',
    '...###...',
    '....#....',
    '....#....',
  ], { fill: C.gold, light: C.goldLight, dark: C.goldDark, outline: C.ink });

  S.sparkle = (color = C.cream, core = C.white, rim = C.emberDark) => sprite([
    '..a..',
    '..b..',
    'abcba',
    '..b..',
    '..a..',
  ], { a: rim, b: color, c: core });

  S.arrow = () => mask([
    '..#####..',
    '..#####..',
    '..#####..',
    '..#####..',
    '#########',
    '.#######.',
    '..#####..',
    '...###...',
    '....#....',
  ], { fill: C.ember, light: C.emberLight, dark: C.emberDark, outline: C.ink });

  S.tray = () => mask([
    '#.........#',
    '#.........#',
    '###########',
  ], { fill: C.cream, light: C.creamLight, dark: C.creamDark, outline: C.ink });

  /** A small right-pointing arrow for diagrams. */
  S.next = () => mask([
    '....#...',
    '....##..',
    '#######.',
    '########',
    '#######.',
    '....##..',
    '....#...',
  ], { fill: C.cream, light: C.creamLight, dark: C.creamDark, outline: C.ink });

  S.plus = () => mask([
    '..##..',
    '..##..',
    '######',
    '######',
    '..##..',
    '..##..',
  ], { fill: C.cream, light: C.creamLight, dark: C.creamDark, outline: C.ink });

  S.question = () => mask([
    '.#####.',
    '###.###',
    '##...##',
    '....###',
    '...###.',
    '..###..',
    '..##...',
    '.......',
    '..##...',
    '..##...',
  ], { fill: C.cream, light: C.creamLight, dark: C.creamDark, outline: C.ink });

  S.gear = (d = 13) => {
    const c = d / 2;
    const inside = (x, y) => {
      const dx = x + 0.5 - c, dy = y + 0.5 - c;
      const r = Math.hypot(dx, dy);
      const a = Math.atan2(dy, dx) + Math.PI / 8;
      const tooth = ((a / (Math.PI / 4)) % 1 + 1) % 1 < 0.5;
      if (r < d * 0.16) return false;
      return r <= d * 0.36 || (r <= d * 0.5 && tooth);
    };
    return bevel(d, d, inside, { fill: C.ember, light: C.emberLight, dark: C.emberDark, outline: C.ink });
  };

  S.puzzle = () => mask([
    '....####........',
    '...######.......',
    '...######.......',
    '....####........',
    '############....',
    '############....',
    '############....',
    '############.##.',
    '..##############',
    '..##############',
    '..##############',
    '..##############',
    '############.##.',
    '############....',
    '############....',
    '############....',
  ], { fill: C.leafLight, light: C.leafPale, dark: C.leafDark, outline: C.ink });

  S.bubble = (typed = 3) => {
    const inside = (x, y) => {
      const X = x + 0.5, Y = y + 0.5;
      const inRect = (X >= 1 && X <= 14 && Y >= 0 && Y <= 9) && !(
        (X < 2 && Y < 1) || (X > 13 && Y < 1) || (X < 2 && Y > 8) || (X > 13 && Y > 8));
      const tail = Y > 9 && Y <= 12 && X >= 3 && X <= 3 + (12 - Y) * 1.4 + 0.5;
      return inRect || tail;
    };
    const dots = [[4, 4], [5, 4], [4, 5], [5, 5], [7, 4], [8, 4], [7, 5], [8, 5], [10, 4], [11, 4], [10, 5], [11, 5]].slice(0, typed * 4);
    return bevel(15, 12, inside, {
      fill: C.cream, light: C.creamLight, dark: C.creamDark, outline: C.ink,
      paint: (x, y) => (dots.some(([a, b]) => a === x && b === y) ? C.d3 : null),
    });
  };

  S.hammer = () => {
    const head = mask([
      '.##########.',
      '############',
      '############',
      '.##########.',
    ], { fill: C.s6, light: C.s7, dark: C.s4, outline: C.ink });
    const handle = mask(['##', '##', '##', '##', '##', '##', '##', '##'],
      { fill: C.wood, light: C.woodLight, dark: C.woodDark, outline: C.ink });
    return compose(head.w, head.h + handle.h - 1, [[handle, 5, head.h - 1], [head, 0, 0]]);
  };

  /** A sheet of paper with a scribbled recipe. `written` is how many of its letters are there already. */
  S.scroll = (written = 99) => sprite([
    '.oooooooooooo.',
    'oBbbbbbbbbbbbo',
    'obwwwwwwwwwwdo',
    'obwkkkwkkkkwdo',
    'obwwwwwwwwwwdo',
    'obwkkkkkwkkwdo',
    'obwwwwwwwwwwdo',
    'obwkkwkkkkkwdo',
    'obwwwwwwwwwwdo',
    'obwkkkkwkkwwdo',
    'obwwwwwwwwwwdo',
    'oBddddddddddDo',
    '.oooooooooooo.',
  ].map((row) => [...row].map((ch) => (ch === 'k' && written-- <= 0 ? 'w' : ch)).join('')), { o: C.ink, B: C.creamDim, b: C.creamLight, w: C.cream, d: C.creamDark, D: C.creamDeep, k: C.creamDeep });

  // ------------------------------------------------------------- movement
  /** Where the loop is: frame `at` of `frames`. `show` sets it and everything that moves reads it. A PNG is frame 0. */
  const clock = { at: 0, frames: 24 };

  /** A sine wave from -1 to 1 that fits `times` whole periods into 24 frames. It is 0 on the first frame, unless it starts at `phase` (0..1). */
  function sway(times = 1, phase = 0) {
    return Math.sin(2 * Math.PI * (clock.at * times / 24 + phase));
  }

  /** How far (0..1) something is on its way that starts over `times` times per loop. It is `phase` on the first frame. */
  function loop(times = 1, phase = 0) {
    return ((clock.at * times / clock.frames + phase) % 1 + 1) % 1;
  }

  /** A flame that breathes: -1 low, 0 as on the PNG, 1 high. */
  function flicker() {
    return Math.round(0.9 * sway() + 0.9 * sway(3));
  }

  /** The colour of a glowing coal at (x, y): each one brightens and dims at its own time. `color` is what it is on the PNG. */
  const HEAT = [C.emberDeep, C.emberDark, C.ember, C.flame, C.flameHot, C.flameCore];
  function coal(color, x, y) {
    const at = HEAT.indexOf(color), start = noise(x, y, 4), wild = at > 2 ? 0.75 : 0.45;
    const now = at + Math.round(wild * (sway(1, start) - Math.sin(2 * Math.PI * start)));
    return at < 0 ? color : HEAT[Math.max(1, Math.min(at > 2 ? 5 : 3, now))];
  }

  /** A shine that sweeps over a sprite once per loop, from the top left. `t` is how far it is. */
  function glint(spr, t = loop(), color = '#ffffff', keep = C.ink) {
    const at = Math.round(t * 2.2 * (spr.w + spr.h)) - 3;
    return { w: spr.w, h: spr.h, data: spr.data.map((row, y) => row.map((c, x) => (
      c && c !== keep && at > 0 && x + y >= at && x + y < at + 3 ? mix(c, color, x + y === at + 1 ? 0.6 : 0.3) : c))) };
  }

  /** Crumbs that fly up from (x, y), one per [start, speed, height, colour], and fall back to where they came from. */
  function crumbs(ctx, x, y, list, mask = () => true) {
    list.forEach(([start, speed, height, color]) => {
      const t = (clock.at - start) / 9;
      if (t <= 0 || t >= 1) return;
      const X = Math.round(x + speed * t), Y = Math.round(y - 4 * height * t * (1 - t));
      if (mask(X, Y)) px(ctx, X, Y, color);
    });
  }

  /** Fireflies at dusk, one per [x, y, start]: each one lights up at its own time and wanders a little. */
  function fireflies(ctx, list, mask = () => true) {
    list.forEach(([x, y, start]) => {
      const age = clock.at - start;
      if (age < 0 || age > 13) return;
      const X = x + Math.round(age / 5), Y = y - Math.round(Math.sin(age / 3) * 1.2);
      if (mask(X, Y)) px(ctx, X, Y, age < 2 || age > 11 ? C.goldDark : age < 4 || age > 9 ? C.gold : C.goldLight);
    });
  }

  /** Paints the art `scale` times as big into `into`, and lets the renderer ask for every other frame of the loop. */
  function show(w, h, scale, paint, frames = 1, into = document.getElementById('art')) {
    const big = canvas(w * scale, h * scale), out = big.getContext('2d');
    out.imageSmoothingEnabled = false;
    into.prepend(big);
    global.FRAMES = frames;
    global.renderFrame = (at) => {
      clock.at = at;
      clock.frames = frames;
      const art = canvas(w, h);
      paint(art.getContext('2d', { willReadFrequently: true }));
      out.clearRect(0, 0, big.width, big.height);
      out.drawImage(art, 0, 0, big.width, big.height);
    };
    global.renderFrame(0);
    ready();
  }

  // ------------------------------------------------------------- scenery
  /** Blocky heightmap: steps of random width, flat across `flats` ([x0, x1, y]). */
  function heights(w, seed, base, spread, step, flats = []) {
    const rand = rng(seed), h = [];
    let cur = base, run = 0;
    for (let x = 0; x < w; x++) {
      const flat = flats.find(([a, b]) => x >= a && x <= b);
      if (flat) { cur = flat[2]; run = 0; } else if (run-- <= 0) {
        cur = Math.max(base - spread, Math.min(base + spread, cur + Math.round((rand() - 0.5) * 2 * step)));
        run = 2 + Math.floor(rand() * 6);
      }
      h.push(cur);
    }
    return h;
  }

  /**
   * Rock texture: sprinkles darker and lighter specks over whatever is there,
   * where `mask` allows. `cols` are [dark, light].
   */
  function grain(ctx, x0, y0, w, h, seed, density, cols, mask) {
    const rand = rng(seed);
    for (let y = y0; y < y0 + h; y++) {
      for (let x = x0; x < x0 + w; x++) {
        const r = rand();
        if (r >= density || (mask && !mask(x, y))) continue;
        px(ctx, x, y, r < density * 0.6 ? cols[0] : cols[1]);
      }
    }
  }

  /** Rounded-rectangle frame: clears the corners and draws a 1px outline. */
  function frame(ctx, w, h, r, outlineColor, inner) {
    const inside = (x, y) => {
      if (x < 0 || y < 0 || x >= w || y >= h) return false;
      const cx = x < r ? r : x >= w - r ? w - r : x + 0.5;
      const cy = y < r ? r : y >= h - r ? h - r : y + 0.5;
      return Math.hypot(x + 0.5 - cx, y + 0.5 - cy) <= r;
    };
    for (let y = 0; y < h; y++) {
      for (let x = 0; x < w; x++) {
        if (!inside(x, y)) ctx.clearRect(x, y, 1, 1);
        else if (!inside(x - 1, y) || !inside(x + 1, y) || !inside(x, y - 1) || !inside(x, y + 1)) px(ctx, x, y, outlineColor);
        else if (inner && (!inside(x, y - 2) || !inside(x - 2, y) || !inside(x + 2, y))) px(ctx, x, y, inner);
      }
    }
    return inside;
  }

  /** The icon moves in icon.gif: this many frames, then it starts over. The first frame is icon.png. */
  const ICON_FRAMES = 24;

  /** A sine wave from -1 to 1 that fits `times` whole periods into the icon's loop. It is 0 on the first frame. */
  function wave(f, times = 1) {
    return Math.sin(2 * Math.PI * f * times / ICON_FRAMES);
  }

  /** Sparks from the fire, one per [x, y, start]: each rises from (x, y) and burns out on the way. */
  function sparks(ctx, list, f, mask) {
    list.forEach(([x, y, start], i) => {
      const age = f - start;
      if (age < 0 || age > 11) return;
      const X = x + Math.round(Math.sin(age * 0.6 + i * 2) * 1.2), Y = y - age;
      if (mask(X, Y)) px(ctx, X, Y, age < 4 ? C.flameHot : age < 8 ? C.flame : C.ember);
    });
  }

  /** The 32×32 mod icon: a roast on glowing stones, buried under turf, on a bevelled tile of soil. */
  function icon(f = 0) {
    const W = 32, H = 32;
    const sub = canvas(W, H);
    const c = sub.getContext('2d', { willReadFrequently: true });
    rect(c, 0, 0, W, H, C.d2);
    const inside = frame(c, W, H, 3, C.ink, null);
    const inner = (x, y) => inside(x, y) && x > 0 && y > 0 && x < W - 1 && y < H - 1;

    // Soil, glowing warmer towards the stones; turf along the top.
    for (let y = 1; y < H - 1; y++) for (let x = 1; x < W - 1; x++) {
      if (!inner(x, y)) continue;
      const lit = Math.max(0, 1 - Math.hypot(x - 15.5, (y - 25) * 1.05) / 21);
      px(c, x, y, shade(soil('dirt', x, y), 0.46 + lit * 0.72));
    }
    glow(c, 15.5, 27, 19 + Math.round(wave(f, 2)), ['#5a2413', C.emberDeep, '#8f3315', C.emberDark, C.ember, C.flame], (x, y) => inner(x, y) && y > 8, 0.8);
    for (let x = 1; x < W - 1; x++) {
      const hang = noise(x, 9, 2) < 0.42 ? 1 : 0;
      for (let y = 1; y < 6 + hang; y++) if (inner(x, y)) px(c, x, y, y < 3 ? turf(x, 0) : y < 5 ? turf(x, 1) : C.leafDark);
      if (inner(x, 6 + hang)) px(c, x, 6 + hang, C.d1);
    }

    sparks(c, [[3, 25, 2], [28, 24, 7], [2, 24, 12], [30, 25, 1], [29, 24, 12]], f, (x, y) => inner(x, y) && y > 7);
    const art = S.buriedRoast(wave(f) > 0.6 ? 1 : 0);
    draw(c, art, -1, -1);
    // Embers between the stones, and in the cracks where they meet the leaf.
    [[1, 28], [1, 29], [2, 30], [8, 26], [8, 27], [8, 28], [8, 29], [9, 30], [15, 26], [15, 27], [15, 28], [15, 29], [14, 30], [16, 30],
      [22, 27], [22, 28], [22, 29], [21, 30], [29, 28], [29, 29], [28, 30], [5, 28], [12, 28], [19, 29], [25, 28], [26, 28]]
      .forEach(([x, y]) => {
        const hot = [5, 12, 19, 25, 26].includes(x) ? 0 : y < 28 ? 2 : 1;
        const flicker = Math.round(Math.sin(2 * Math.PI * f / 8 + x * 1.7 + y) - Math.sin(x * 1.7 + y)); // 0 on the first frame
        if (inner(x, y)) px(c, x, y, [C.ember, C.flame, C.flameHot][Math.max(0, Math.min(2, hot + flicker))]);
      });

    // Bevelled edge: lit along the top and left, in shadow along the bottom and right.
    frame(c, W, H, 3, C.ink, null);
    for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
      if (!inner(x, y)) continue;
      const tl = !inner(x - 1, y) || !inner(x, y - 1), br = !inner(x + 1, y) || !inner(x, y + 1);
      if (tl && !br) px(c, x, y, y < 6 ? C.leafPale : C.d7);
      else if (br && !tl) px(c, x, y, C.d0);
    }
    return sub;
  }

  /** Marks the page as finished once fonts are loaded (the renderer waits on this). */
  function ready() {
    document.fonts.ready.then(() => requestAnimationFrame(() => { document.body.dataset.ready = '1'; }));
  }

  function param(name, fallback) {
    const v = new URLSearchParams(location.search).get(name);
    return v === null ? fallback : v;
  }

  global.PX = {
    C, rng, canvas, px, rect, scaled, shade, mix, dither, vGradient, glow, sprite, bevel, mask, draw, compose,
    outline, shaded, texture, textures, S, soil, turf, steam, pit, heights, grain, frame, icon, sparks,
    clock, sway, loop, flicker, coal, glint, crumbs, fireflies, show, ready, param,
  };
})(window);
