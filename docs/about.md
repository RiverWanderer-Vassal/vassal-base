# About, box covers and Privacy (`vbase.about`)

The About pattern for every module of a published game, as settled for the C&C UE modules (2026-12-12/13) and
made standard for every module. Each module supplies its own names, pictures and links.

## The About window (`About.show`)
Help > About (and About... on a Start Screen), top to bottom:
1. **Picture:** box art, the module's title and the version, and nothing else. No wording in the picture; all text
   goes below it, readable at normal size.
2. **Heading line:** `About.heading(designer, game)`: "A Vassal module for Richard Borg's Commands & Colors:
   Napoleonics." No scope line ("covers base game and expansions").
3. **Notice:** `About.notice(publisher, policyName, policyUrl, game, designer)`, three short lines:
   "Produced under <Publisher>'s <policy>." (the policy's name links to its page); "All original game content for
   <Game> is copyright and TM <Publisher>, and may be used only under that policy."; "Unofficial: not a <Publisher>
   product, and not endorsed by <Publisher> or <Designer>." "Unofficial" is said once only. A publisher with no
   published policy: the first line goes and the second says only whose the content is. Where a publisher has its
   own wording, pass your own lines to `Spec.notice`.
4. **Buttons:** Credits, Find a copy (left out of Guest builds: no `findCopy`), Licence, Privacy, Close. Vassal's
   logo and version small at the bottom right (`VassalFix.vassalBadge`).
5. Text always wraps, never cut. One About window at a time (a second call brings it to the front).

Wire it through the Vassal fix, so it sits where the system puts About:
```java
if (vbase.vassalfix.VassalFix.install(() -> vbase.about.About.show(null, MyGame.about()))) return;
```
`About.image("about.png")` reads a picture from the module's images.

## Box covers: hover to front, click to buy (`Box`, `Picture`)
When the picture shows several overlapping box covers, give each a `Box`: its visible area in the picture's own
pixels, the box's page on the publisher's site, and a tooltip naming it; with `lift(cover, cx, cy, h, deg)` the
whole cover drawn at the front. Hovering any visible part brings the whole box to the front (drop shadow and edge),
and all of it opens its page until the pointer leaves it. A Start Screen uses the same `Picture` component, so it
behaves the same way.

## Start Screen and scenario browser (a game's own)
- No pre-game bar at all: no Display/Style/Pieces menu, no Vassal toolbar buttons, no chat on the Start Screen or in
  the browser. Display settings stay in Preferences and on the game's toolbar on the battlefield.
- The game toolbar appears only on the battlefield. The window opens fitted to the page, capped at the screen size.
- Privacy is reached from About, not from the Start Screen.

## Privacy page (`Privacy.html`)
Short and plain, only the sections for the module's real features (`Privacy.Feature`), in this order: intro; Secure
dice; Reporting a problem or sending feedback; Game files sent for support; How it is used; Server records (when
any feature uses the server); Turn-based games and Discord (or Discord status alone); Your data; Last updated.
Nothing about Vassal passwords. Every statement must match what the service does: when a retention period changes in
the service, change this text in the same release.

## Licence and notices outside About
- `module/LICENSE.txt` and the README carry the full notice and a "Reusing this module" section (the publisher's
  content may be reused only under its own terms, else ask it; neither code licence grants any right in it).
- No publisher rule book, playbook or rules HTML inside the .vmod: Help > Rules opens the publisher's own published
  copies. Player aids and reference cards used as component art may stay.
