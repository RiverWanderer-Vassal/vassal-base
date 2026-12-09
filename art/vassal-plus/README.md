# Vassal Plus mark (drafts)

A mark for modules built on vassal-base: the About badge beside "Vassal Engine", Dock icon tiles,
the shared Discord application's picture and the pending-moves helper in the menu bar.

It must never be mistaken for the official Vassal logo (a gold serif V on olive hexes), so none of the
drafts uses a serif V, gold-on-olive or a cluster of hexes.

| Draft | What |
|---|---|
| A `vassal-plus-hex` | one navy hex with an amber plus |
| B `vassal-plus-vtile` | a rounded navy tile with a white sans-serif V and an amber plus |
| C `vassal-plus-counters` | two stacked counters, red behind navy, with an amber plus |

`drafts/svg/` holds the sources (1024 x 1024 view box, shapes only, no fonts). `drafts/png/` holds each draft
rendered straight from the SVG at 1024, 512, 256, 128, 64, 32 and 16 pixels (not scaled down from the master).
`drafts/preview.png` shows them all on light and dark backgrounds.

Re-render: `node art/vassal-plus/render.js <out folder> art/vassal-plus/drafts/svg/*.svg` (Playwright with Chromium).

Original artwork made for this repository; LGPL 2.1 with the rest of the repo.
