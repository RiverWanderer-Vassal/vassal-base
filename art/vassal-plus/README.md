# Vassal Plus icon

The Discord variant of the Vassal logo (the V over blue, red and green hexes, as in the Vassal Discord art) with a bold 3D plus in Discord blurple (#5865F2) across its bottom right quadrant, kept as far
from the V as the quadrant allows. For modules built on vassal-base: About badge, Dock tile, the shared Discord
application's picture and the pending-moves helper.

| File | What |
|---|---|
| `vassal-plus.svg` | source, 1024 x 1024, all vector: the logo and the plus |
| `png/vassal-plus-<size>.png` | rendered from the SVG at 1024, 512, 256, 128, 64, 32 and 16 pixels |
| `preview.png` | the icon at 512 and the small sizes on light and dark backgrounds |
| `vassal-discord-logo.svg` | the base: the Discord variant of the Vassal logo, vector |

Re-render: `node art/vassal-plus/render.js <out folder> art/vassal-plus/vassal-plus.svg` (Playwright
with Chromium).

The Vassal logo belongs to the Vassal project (LGPL 2.1, as this repo); the hex colours are the Discord variant's. The plus is original to this repo.
