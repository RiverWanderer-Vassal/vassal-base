# Vassal Plus icon

The Vassal logo with a bold 3D plus in Discord blurple (#5865F2) across its bottom right quadrant, kept as far
from the V as the quadrant allows. For modules built on vassal-base: About badge, Dock tile, the shared Discord
application's picture and the pending-moves helper.

| File | What |
|---|---|
| `vassal-plus.svg` | source, 1024 x 1024; the logo is embedded as a picture, the plus is drawn shapes |
| `png/vassal-plus-<size>.png` | rendered from the SVG at 1024, 512, 256, 128, 64, 32 and 16 pixels |
| `preview.png` | the icon at 512 and the small sizes on light and dark backgrounds |
| `vassal-logo-512.png` | the base: the largest Vassal logo Vassal ships (512 px, from its macOS VASSAL.icns) |

The largest Vassal logo is 512 px, so in the 1024 master the logo part is scaled up from 512; the plus is sharp at
every size. Re-render: `node art/vassal-plus/render.js <out folder> art/vassal-plus/vassal-plus.svg` (Playwright
with Chromium).

The Vassal logo belongs to the Vassal project (LGPL 2.1, as this repo). The plus is original to this repo.
