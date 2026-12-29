# vassal-base

Shared Vassal system and integration code for Vassal modules: what any module needs from Vassal itself and from
the services around it, with no game rules. Copied, at a release tag, by
[RiverWanderer-Vassal](https://github.com/RiverWanderer-Vassal)'s vassal-module-core; any Vassal module may use it
under the licence below. cc-ue-core (the Commands & Colors Ultimate Edition modules) copies none of it: it has its
own versions of much of this, and ports a change by hand when it wants one.

Works with stock Vassal 3.8.0 and later; compiled for Java 11 (`--release 11`), using only standard Java and
Vassal's API.

## What it has
| Package | What | Doc |
|---|---|---|
| `vbase.discord` | The player's Discord status: the game, where it stands and who is playing, with the module's picture, through the shared "Vassal" Discord application | [docs/discord.md](docs/discord.md) |
| `vbase.fair` | Fair Play dice: secured rolls from the Fair Play service, signed and checked on every computer, in games between players | [docs/fair-play.md](docs/fair-play.md) |
| `vbase.room` | Turn-based play on the server: the game's moves kept in a room, live when both are in, Discord notes, move timers; "Anyone up for a game?" asks for an opponent on Discord | [docs/rooms.md](docs/rooms.md) |
| `vbase.hands` | Hidden hands: the Fair Play service deals the cards, locked to the seat that holds them, so no computer or save holds another player's hand | [docs/hands.md](docs/hands.md) |
| `vbase.sealed` | Sealed, then revealed: a secret choice both sides make at once (e.g. assigning units), sealed on each computer and opened together, checked everywhere | [docs/sealed.md](docs/sealed.md) |
| `vbase.undo`, `vbase.ui` | Undo and Redo for every module: the rules (never past dice, cards or anything hidden being shown; only your own steps; no limit solo), the two arrow buttons with their hovers and keys, readable greyed buttons, and a ready record for modules built on Vassal's commands | [docs/undo.md](docs/undo.md) |
| `vbase.vassalfix` | Code standing in for Vassal until a Vassal release has it: one About where the system puts it, an About box per system with the Vassal Engine badge, the module's own icon (Mac Dock; window and taskbar icons on Windows and Linux), and the module's name (not "java") in the Mac Dock | [docs/vassal-fixes.md](docs/vassal-fixes.md) |
| `vbase.pending` | Pending moves: modules report the games waiting on the player, and a small helper outside Vassal (shipped inside the modules) shows the count in the menu bar or tray after they close | [docs/pending-moves.md](docs/pending-moves.md) |
| `vbase.badge` | The pending-moves badge switch for a module: a preference, a question asked once, and the module's line for the helper (`PendingBadge.start`) | [docs/pending-moves.md](docs/pending-moves.md) |
| `vbase.about` | The About window for a module of a published game: picture with box covers that lift on hover and open the publisher's pages, the heading and notice lines with the policy linked, Credits, Find a copy, Licence, Privacy; the Privacy page built from the module's real features | [docs/about.md](docs/about.md) |
| (docs only) | Guidance for building and maintaining a standard Vassal module with an AI assistant, so every AI change can be examined and reverted by a human: short and full texts, a module checker, an issue form and GitHub workflows | [docs/ai-rules/](docs/ai-rules/README.md) |
| `vbase.ui` (map and hands) | The "Vassal+" map buttons at the top right of a map (zoom in, zoom out, whole map, comment) and hand windows placed and sized freely, kept per screen arrangement; `Settings` names Vassal's Preferences per system | [docs/map-and-hands.md](docs/map-and-hands.md) |

| `vbase.open` | Which module is open: a hidden heartbeat marker beside a delivered .vmod while it is open, so a delivery replaces it only when it is really closed (Vassal keeps no file handle on a loaded module) | [docs/open-marker.md](docs/open-marker.md) |

Planned, one release at a time: game logs, issue and test reports
through the report service, module update check ([docs/roadmap.md](docs/roadmap.md)).

## Using it
A module core copies the base at a release tag; it never builds against `main`:
```
tools/sync-base.sh v0.1.0 [source folder] [tools folder]
```
This copies `java/src/vbase/` (with `BASE_VERSION`) and the shared tools (`vassal-lib.sh`, `jdk-check.sh`,
`deprecation-check.sh`, `sync-base.sh`, `base-drift-check.sh`). [CHANGES.md](CHANGES.md) says what each release asks of the cores.

A copy is never edited. Each copying repo's build runs `tools/base-drift-check.sh`, which fails when any copied file
differs from the tag in `BASE_VERSION`: change the code here, release it, then sync.

## Layout
| Path | What |
|---|---|
| `java/src/vbase/` | the code, one package per service |
| `java/test/vbase/` | tests that need no module (each core tests the rest inside its own modules) |
| `docs/` | one page per service, and the roadmap |
| `tools/` | Vassal download (`vassal-lib.sh`), JDK-internal and deprecated-API checks, `sync-base.sh`, `base-drift-check.sh` |
| `build.sh` | compiles against Vassal 3.8.0, runs the tests on 3.8.0 and the current Vassal; ends `BUILD OK` |

## Licence
GNU Lesser General Public License, version 2.1, as Vassal itself: [LICENSE](LICENSE).
