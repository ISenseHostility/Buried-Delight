<img src="logo.gif" alt="Buried Delight" width="520">

# Branding

The logo, banners, diagrams, section headers and badges for Buried Delight.
They are all drawn in code, from the HTML pages in [`src/`](src), and rendered
to GIF and PNG with Chromium, so they stay crisp and can be re-rendered when
something changes.

## Assets

| File | Size | Used for |
| --- | --- | --- |
| [`icon.gif`](icon.gif) | 512 × 512 | Project avatar on CurseForge |
| [`logo.gif`](logo.gif) | 1089 × 300 | Icon and wordmark, transparent background |
| [`banner.gif`](banner.gif) | 1600 × 512 | Hero banner at the top of the README and the CurseForge page |
| [`how-to-cook.gif`](how-to-cook.gif) | 1600 × 432 | The six steps from an empty hole to dinner |
| [`steam.gif`](steam.gif) | 1600 × 432 | What the steam above a pit means |
| [`soils.gif`](soils.gif) | 1600 × 400 | The seven soils, their bonus and a dish for each |
| [`footer.gif`](footer.gif) | 1600 × 208 | Closing banner |
| [`headers/`](headers) | 1600 × 160 | Section headers |
| [`badges/`](badges) | 80 px high | Download, loader, version and dependency badges. Show them at `height="40"` |
| [`items/`](items) | 64 × 64 | Every item texture at 4×, for the tables in the README and on the CurseForge page. Show them at 32 px |
| [`soils/`](soils) | 64 × 64 | A block of each soil, for the same tables |
| [`../common/src/main/resources/buried_delight.png`](../common/src/main/resources/buried_delight.png) | 256 × 256 | The in-game mod icon (mod list, Mod Menu) |

The full-width images share the same width, so they line up when shown at 100%.
The badges are rendered at twice their display size so they stay sharp on
high-density screens.

Every GIF has a PNG of the same name next to it: its first frame, for places
that don't show GIFs. Don't delete those, because older versions of the
CurseForge page load them.

## Where they're used

- [`README.md`](../README.md) uses relative paths.
- [`curseforge.html`](../curseforge.html) (pasted into CurseForge's description
  editor in source mode) loads the images from
  `https://raw.githubusercontent.com/ISenseHostility/buried-delight/HEAD/branding/…`
  (`HEAD` is the repository's default branch), so they only show up once this
  folder is on the default branch.
- The READMEs of the `1.21.1` and `1.20.1` branches load the banner the same way, as a PNG.

## Rendering

```bash
cd branding && npm install
```

```bash
npx playwright install chromium
```

```bash
npm run render
```

To render only some of it, pass a part of the file name: `npm run render -- headers/`.
`npm run render -- .gif` renders only what moves, and `npm run render -- sprites` makes a preview sheet of every sprite, in `build/`.

[`render.js`](render.js) lists every output: to add a section header, add a line
to its `headers` list and run the render again. The diagrams and item icons read
the mod's own textures from `common/src/main/resources`, so they follow along
when a texture changes.

| Source | What it draws |
| --- | --- |
| [`src/lib/pixel.js`](src/lib/pixel.js) | Palette, sprites, soils, steam and the cut-open cooking pit, and helpers for movement, dithered gradients, glows and lit shapes. The 32 × 32 mod icon is `PX.icon()` |
| [`src/lib/base.css`](src/lib/base.css) | Fonts, the wordmark styles and chips |
| [`src/icon.html`](src/icon.html) | The mod icon, `?scale=` sets the size |
| [`src/logo.html`](src/logo.html) | Icon and wordmark |
| [`src/banner.html`](src/banner.html) | The hero banner (200 × 64 pixels at 8×) |
| [`src/how-to-cook.html`](src/how-to-cook.html), [`src/steam.html`](src/steam.html), [`src/soils.html`](src/soils.html) | The diagrams |
| [`src/header.html`](src/header.html) | Section headers, `?title=…&icon=…` |
| [`src/badge.html`](src/badge.html) | Badges, `?kind=platform\|loader\|requires\|minecraft` |
| [`src/item.html`](src/item.html) | One item texture (`?texture=…`) or block of soil (`?soil=…`), scaled up |
| [`src/footer.html`](src/footer.html) | The footer |
| [`src/sprites.html`](src/sprites.html) | A preview sheet of every sprite (not published) |

## Movement

A page that moves hands its drawing to `show` in [`pixel.js`](src/lib/pixel.js),
which draws one frame at a time. `clock` holds the current frame, and everything
that moves reads it, mostly through `sway`, `loop` and `flicker`. A frame takes
80 ms.

- The first frame has to be the picture without any movement, because it's also
  the PNG.
- Use a multiple of 24 frames, so that everything is back in its place at the end
  of the loop.
- To add movement to a page, list it with `moving` in [`render.js`](render.js).

## Palette

| Name | Hex | Use |
| --- | --- | --- |
| Ink | `#1a0f0c` | Outlines |
| Soil | `#2d1b13` | Panels, badge labels, chips |
| Lit soil | `#5c3c26` | Top edges, the ground near the stones |
| Cream | `#f6e7c6` | Text, "Buried" in the wordmark |
| Ember | `#ee7429` | Accent colour, "Delight" in the wordmark, the fire stones |
| Leaf | `#93cd52` | Turf, leaves, captions |
| Gold | `#f6c443` | Sparkles, the hottest embers |
| Dusk | `#4d2f63` → `#f59b51` | The sky |

## Credits

- Fonts: [Jersey 10](https://fonts.google.com/specimen/Jersey+10),
  [Silkscreen](https://fonts.google.com/specimen/Silkscreen) and
  [Pixelify Sans](https://fonts.google.com/specimen/Pixelify+Sans), under the
  SIL Open Font License 1.1 (see [`src/fonts/OFL.txt`](src/fonts/OFL.txt)).
- CurseForge and GitHub glyphs: [Simple Icons](https://simpleicons.org/) (CC0).
  The names and logos belong to their owners.
- The drawing engine comes from [Primitive Start](https://github.com/ISenseHostility/PrimitiveStart).
- Everything else (pixel art, layouts, item textures) is part of Buried Delight, under the
  [MIT License](../LICENSE).
