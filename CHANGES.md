# Changes

What each release asks of the cores that copy it. Newest first.

Only vassal-module-core copies vassal-base (`tools/sync-base.sh`). cc-ue-core takes no code from here and has no
`sync-base.sh` (checked against its main, 2026-12-21): where an entry says "both cores", cc-ue-core ports the change
by hand if it wants it.

## v0.22.2: Sign in with Discord says which module it starts from; drift check
- `RoomLink.Notes.linkUrl(serviceUrl, secret, module)`: the sign-in names the module it starts from (fairplay-service
  0.6.59), so the signed-in page's "Join the Discord server" link leads to this game's invite, not a C&C module's role
  invite. `TurnBased` passes `host.serviceModule()`. This change was first made only in vassal-module-core's copy
  (its #68, 25 Dec 2026, which wrote `BASE_VERSION` v0.22.2 before this tag existed); it is now made here, the same code.
- New `tools/base-drift-check.sh`: fails when a repo's copy of `java/src/vbase` or the base's tools differs from the
  tag in `BASE_VERSION`. `tools/sync-base.sh` copies it from now on.
- **vassal-module-core:** sync v0.22.2. The v0.22.1 `sync-base.sh` doesn't know the new tool, so run the sync twice
  (the second run is the new script). Add `tools/base-drift-check.sh` to `core-files.txt` and run it from `build.sh`.
  Code is unchanged from its #68: the vbase files must come out identical.

## v0.22.1: sync-base.sh survives its own update
- `tools/sync-base.sh` reads itself whole before it runs and replaces its tools by rename, so a run that brings a new
  copy of the script no longer dies before writing `BASE_VERSION`.
- **vassal-module-core:** sync; nothing else.

## v0.22.0: Anyone up for a game?
- New `vbase.room.AskForGame`: Tools > Anyone up for a game?… (and on the Turn-based button's menu) posts the player's ask for
  an opponent in a channel of the Vassal Integration Services Discord server (docs/rooms.md; Mark, 2026-12-22). Started
  by `TurnBased.start`; a module that never starts it shows nothing. Needs fairplay-service 0.6.39; before that, or for
  a module not in the service's `LFG` list, the window says asking is switched off.
- `vbase.about.Privacy`: the turn-based section says what an ask posts and when it is removed.
- **vassal-module-core:** sync and add `java/src/vbase/room/AskForGame.java` to the copied files. Each module: sync, move the
  Privacy page's date (`PRIVACY_UPDATED`), and add the `ask.*` texts to its translations if it has any.

## v0.21.0: which module is open
- New `vbase.open.OpenMarker`, started by `VassalFix.install`: while a delivered build (a version stub beside its
  .vmod) is open, a hidden `.<file>.vmod.open` beside it holds the computer's name and a heartbeat, rewritten every
  minute and removed on close; older than 5 minutes means closed (a crash). Vassal keeps no file handle on a loaded
  .vmod, so a lock check can't tell (Mark, 2026-12-21). A player's own copy gets no marker.
- **Both cores:** sync and add `java/src/vbase/open/OpenMarker.java` to the copied files. A delivery refuses only
  when this marker is fresh, or a Vassal Player's command line names that exact .vmod.

## v0.20.2: a clear surround in the Dock
- `vbase.vassalfix.ModuleIcon`: a picture too wide or tall to crop now stands on its own on the Dock and window
  icons, rounded, with its shadow, outline and Vassal's badge on its own corner and clear (transparent) space round
  it; no ground is drawn under any About picture, so its own transparency shows (Mark, 2026-12-21: "transparent
  backgrounds please").
- **Both cores:** sync; nothing else.

## v0.20.1: a light surround in the Dock
(First tagged v0.18.1 by mistake, after v0.20.0; the same code. Sync v0.20.1.)
- `vbase.vassalfix.ModuleIcon`: a picture too wide or tall to crop now sits on very light grey (#F2F2F2) on the Dock
  tile and window icons, not on a darkened blur of itself (Mark, 2026-12-21).
- **Both cores:** sync; nothing else.

## v0.20.0: AI guidance 3.1, saved games and setups
- `docs/ai-rules/` version 3.1: an AI may edit pre-defined setups and saved games to keep them in line with the
  module, through the new `tools/vsav.py` (a `.vsav` as text and back, XZ or older obfuscated form) with a text copy
  in `setups/`, so each change is a diff; then the save is opened in Vassal. `tools/check_module.py` checks setups
  read as saved games, flags a setup not refreshed when pieces changed, and fails when a text copy differs. Link to
  a worked example repository.
- **Both cores:** nothing to do. No code changed.

## v0.19.0: guidance for building standard Vassal modules with AI
- New `docs/ai-rules/` (version 3.0): guidance for building and maintaining a standard Vassal module with an AI
  assistant: the short `AGENTS.md`, the full rules, an advanced GitHub level, `tools/check_module.py`, an issue form and
  four workflows. A module repository copies the folder's contents; see its README.
- **Both cores:** nothing to do. No code changed.

## v0.18.0: map buttons and hand windows
- New `vbase.ui.MapButtons` (docs/map-and-hands.md): the "Vassal+" map buttons at the top right of a map, over the map
  (zoom in, zoom out, the whole map, and an optional comment button).
- New `vbase.ui.HandWindows`: a hand or private map in its own window opens fitted to its contents the first time, is
  moved and resized freely, and opens again as the player left it, kept per arrangement of screens and always on a
  screen.
- **Both cores:** sync and list `vbase/ui/MapButtons.java`, `vbase/ui/HandWindows.java` as core files. Modules call
  `MapButtons.add(map, ...)` for each play map and `HandWindows.manage(hand, prefix)` for each hand window.

## v0.17.0: "Settings" on recent Macs
- New `vbase.ui.Settings`: `name()` is "Settings" on macOS 13 and later (the application menu's item there), else
  "Preferences"; `where()` is "Settings (Cmd+,)" / "Preferences (Cmd+,)" on a Mac, "File > Preferences" elsewhere.
- Player text that pointed to Preferences now uses it: the badge's question and no-tray note, the Privacy page, the
  Dock-name note. `fair.why.off` now reads "Fair Play is turned off on this player's computer" (it describes the other
  player's computer, whatever its system).
- **Both cores:** sync, list `vbase/ui/Settings.java` as a core file, and use `Settings.where()` in their own player
  text that names Preferences (vassal-module-core: `vmcore.GameLogs`).

## v0.16.0: the module's icon and the pending-moves helper on Windows and Linux
- `vbase.vassalfix`: on Windows and Linux the module's tile (the Mac Dock's) is set on the Player window and every
  window the module opens after it, at 16 to 256 px, so the taskbar, dock, Alt-Tab and title bars show the module, not
  Vassal (`ModuleIcon.windowIcons`, `setWindowIcons`). Nothing to call: `VassalFix.install` does it.
- `vbase.pending` (helper 0.16.0): a square tray mark at the tray's size on Windows and Linux (the 22 px menu bar
  picture was cut off in a 16 px Windows tray); "Open Vassal" also finds `/usr/share/vassal` (.deb, .rpm) and Vassal's
  Flatpak (started with `flatpak run`); inside the Flatpak the pending folders and autostart use the player's real
  folders, and start at login goes through `flatpak run`.
- `vbase.badge`: on a Linux desktop with no tray the badge is not offered (no question, no install); turning it on
  says why and turns it back off.
- **Both cores:** sync; nothing else. Windows and Linux desktop runs still to do (docs/pending-moves.md).

## v0.15.0: the About pattern
- New `vbase.about` (docs/about.md): `About.show` (picture, heading, three notice lines with the policy linked,
  Credits, Find a copy, Licence, Privacy, Close, Vassal badge; wraps; one at a time), `Box` and `Picture` (box covers
  lift to the front on hover and open the publisher's page, for About and a Start Screen), `Privacy.html` (the page
  from the module's real features).
- **Both cores:** sync, and list `vbase/about/*` as core files. A module of a published game passes its About to
  `VassalFix.install(() -> About.show(null, spec))`; nothing changes for a module that doesn't.

## v0.14.0: Fair Play with Discord sign-in, and bans
- `DiceService.newGame` sends the player's secret (vbase.room's Identity notes secret, as /players/* take) so the
  service knows who started the game. Needs fairplay-service 0.6.15 (PR 48): for the modules in its REQUIRE_SIGNIN
  (Waterloo200, Fleet, HereIStand) a game without a signed-in player is refused (`Refused.signIn()`, 401), and a
  banned account (Mark bans through his Discord server) is refused everywhere (`Refused.banned()`, 403).
- `FairPlay`: refused for sign-in, the roll is made here (logged as not secured) and the player is offered the
  "Sign in with Discord" window, once a session; signed in, rolls are secured again. Banned: said plainly in the chat,
  rolls here, not secured. No dead end. `FairPlay.retry()`.
- `TurnBased`: starting a turn-based game when sign-in is needed says so and opens the sign-in window; a banned
  account is told plainly (start, claim, moves).
- **Both cores:** sync. A module that starts service games itself (Here I Stand's hidden hands) should handle
  `Refused.signIn()` and `Refused.banned()` the same way (`DiceService.signInWindow` opens the window).

## v0.13.0: the badge asks the service while every module is closed
- `TurnBased.badge`: signed in with Discord, the helper gets one read-only key per computer and asks the service for
  every module's waiting turn-based games at once (source `turnbased`, `GET /players/waiting`): every five minutes
  while the player has unfinished games, at the helper's start and from its **Refresh** item (v0.12.10), and when a module
  starts or a move is made. Not signed in, the module reports the open game itself, as before. Needs fairplay-service
  with `/players/waiting` (migration 0014); with an older service nothing changes.
- `vbase.pending`: `Pending.refresh(source)` (the server is asked at the helper's next look, whatever its interval),
  `Pending.serverWorks(source)`; a refused key (401 or 403) empties its list and gets no timed checks until a new key or
  Refresh. Helper version 0.13.0.
- **Both cores:** sync; nothing else.

## v0.12.10: Refresh, and servers asked at once on start
- `vbase.pending`: the helper asks every game server as it starts and from its menu's new Refresh item, whatever the
  source's interval says. When a server's answer has `active: 0` (no unfinished games there) and nothing waiting, that
  source gets no timed checks until its module writes its source file again (starts) or Refresh; otherwise its interval
  (five minutes from rooms) as before. Helper version 0.12.10.
- **Both cores:** nothing required. Servers may add `active` (count of the player's unfinished games) to their answer.

## v0.12.9: the mark in full colour always
- `vbase.pending`: the helper's menu bar mark is no longer faded when no games wait (it also starts and finds Vassal);
  the red pill still gives the count. Helper version 0.12.9.
- **Both cores:** nothing required.

## v0.12.8: Bring to front for a running Vassal
- `vbase.pending`: on a Mac, a running Vassal's menu item has "Bring to front", which brings its Module Manager forward
  (or, when that is not in the Dock, one of its games), by process id through AppKit and, for the Module Manager, by
  its app through Launch Services; no permission is asked. "Quit this Vassal (if it is stuck)" stays below it.
  Helper version 0.12.8.
- **Both cores:** nothing required.

## v0.12.7: the helper closes a stranded Vassal itself
- `vbase.pending`: on a Mac, a Module Manager that is not a Dock app at all, and whose games (if any) are not Dock apps
  either, for a minute and three looks, is closed by the helper with those unseen games, logged, and noted in the menu
  ("Closed a hidden Vassal ..."). One in the Dock (even hidden with Command-H) or with a game the player can see is
  never closed; it keeps "Quit this Vassal".
  Helper version 0.12.7.
- **Both cores:** nothing required.

## v0.12.6: a hidden Vassal is said to be hidden
- `vbase.pending`: on a Mac, a running Module Manager that isn't a shown Dock app (macOS's `lsappinfo`) is listed as
  "running in the background, no window", with "Quit this Vassal" beside it. Helper version 0.12.6.
- **Both cores:** nothing required.

## v0.12.5: quit a running Vassal from the pending-moves menu
- `vbase.pending`: a running copy's item is a submenu with "Quit this Vassal", which ends its Module Manager as a
  normal quit would; one left running with no window after a crash can't otherwise be found. Helper version 0.12.5.
- **Both cores:** nothing required.

## v0.12.4: no false "(running)" for Vassal
- `vbase.pending`: the running check never counts the helper itself (or any pending-moves helper), and outside
  Windows never counts a process whose command line the system hides, so a Vassal whose Java runs the helper no longer
  shows "(running)" after a restart. A copy's own name reads "Vassal", not "VASSAL", in the menu. Helper version 0.12.4.
- **Both cores:** nothing required.

## v0.12.3: update answers kept by an older helper are asked again
- `vbase.pending`: each kept update answer names the helper version that got it; a new helper asks again at once
  rather than trusting an older one's answer (an older helper's "answer too long" held back the Vassal notice).
  Helper version 0.12.3.
- **Both cores:** nothing required.

## v0.12.2: the pending-moves mouseover shows the helper's version
- `vbase.pending`: the mark's mouseover reads "Vassal Helper 0.12.2" with how things stand on the line below, as
  Dropbox's does. Helper version 0.12.2.
- **Both cores:** nothing required.

## v0.12.1: the Vassal update notice works
- `vbase.pending`: the Vassal update check asks GitHub for the latest release alone (`releases/latest`, about 20 KB).
  Vassal's full release list is about 1.7 MB a page, over the 1 MB an answer may be, so the check never got an answer
  and no Vassal update was ever shown. Helper version 0.12.1.
- **Both cores:** nothing required.

## v0.12.0: the pending-moves badge switch, standard in every module
- `vbase.badge.PendingBadge.start(() -> "<key>")` (Mark, 10 Dec 2026: "The widget is good. Promote it to standard";
  asked once for all modules): a General preference; a module new to this computer turns itself on when the helper is
  installed, else takes the player's last answer in any module (a shared file beside the helper), and asks only when
  there is none. On: `Install.ensure(true)`, `Pending.module(...)` with the
  module's version and its full releases on vassal-module-issues (tag `<key>-vX.Y.Z`), `TurnBased.badge(...)`. Off:
  this module's line only (`Pending.remove`). `PendingBadge.stop()` as the module closes. No question under `vbase.test`.
- **vassal-module-core:** sync; call `PendingBadge.start` in every module's addTo, with its release key; add
  `vbase/badge` to core-files.txt. **cc-ue-core:** may use it the same way (key e.g. `ccn`), or keep its own switch.
## v0.11.2: pending moves tells Vassal dev builds from releases
- `vbase.pending`: "Open Vassal" starts the newest published release installed; development builds (a `-SNAPSHOT`
  library in Vengine.jar's Class-Path, or a version with more than numbers) are listed under "Open a Vassal dev build",
  and the Vassal update notice is measured against the newest release installed, so a dev build never hides it.
  jpackage-built apps (Contents/app) show as running too. Helper version 0.11.2.
- **Both cores:** nothing required.

## v0.11.1: a larger pending-moves mark
- `vbase.pending`: the helper's menu bar mark is drawn at the bar's full height (22 points, 44 pixels on Retina)
  instead of 18, to match the other menu bar icons; the pill is unchanged. Helper version 0.11.1.
- **Both cores:** nothing required.

## v0.11.0: turn-based games feed the pending-moves badge
- `TurnBased.badge(source, label)`: while the player has the badge on, turn-based play reports this module's games
  waiting on them to `vbase.pending` (from the service's game list when signed in with Discord, else the open game),
  when a game opens, after each move and every five minutes. `docs/rooms.md`, "Using it".
- **vassal-module-core:** sync; where the module's badge switch is on, call `TurnBased.badge(...)` beside
  `Install.ensure(true)`, and `TurnBased.badge(null, null)` with `Pending.remove(...)` when off. **cc-ue-core:** nothing
  required.

## v0.10.1: pending moves greys out a running Vassal
- `vbase.pending`: the helper's "Open Vassal" items are greyed out, marked "(running)", for a copy of Vassal whose
  Module Manager is already open (`Installs.Copy.running`). Helper version 0.10.1.
- **Both cores:** nothing required.

## v0.10.0: Discord options as in the C&C UE modules
- Tools menu: **Turn-based games…** and **Sign in with Discord…** below Vassal's dividing line (`vbase.ui.ToolsMenu`),
  worded as CCN UE. Sign in with Discord opens the "Discord notes" window (sign in, Unlink, Refresh, notes for new games
  and this game), replacing the old one-step "Discord notes when it is my move…". The Discord status preference reads
  "Show on my Discord status", as CCN UE.
- **vassal-module-core:** sync. A module that translates `tb.menu.discord` or `tb.discord.link`/`linked` uses the new
  `tb.tools.*` and `tb.discord.*` keys. **cc-ue-core:** nothing required.

## v0.9.1: pending moves menu refresh
- `vbase.pending`: the helper's menu shows a settings change at once (a watched folder added or dropped, notices,
  update checks) and looks again straight away, instead of at the next 20-second tick. Helper version 0.9.1.
- **Both cores:** nothing required.

## v0.9.0: pending moves
- `vbase.pending`: pending moves. Modules report waiting games (`Pending.report`), a game server
  (`Pending.server`) or a watched folder of move files (`Pending.watch`); the helper (`Install.ensure`) shows the
  count in the menu bar or tray, outside Vassal. No Vassal classes. See docs/pending-moves.md.
- **Both cores:** nothing required. To take it up: an opt-in badge preference (off by default), `Install.ensure(true)`
  at load when on, `Install.uninstall()` when turned off, and the family's sources (docs/pending-moves.md).

## v0.8.1: Sealed.wanted()
- `vbase.sealed.Sealed.wanted()`: whether a choice made now would be sealed, so a module can keep a side's moves on its
  own computer until it seals (2nd Fleet). **vassal-module-core:** sync. **cc-ue-core:** nothing required.

## v0.8.0: hidden hands extras
- `vbase.hands`: `HandService.pass` (a held card to another seat, only it can open it), `show` (a private review of
  another seat's hand), `draw` (a public draw to the table, `Hands.TABLE`), `deck` and `register(..., aside, ...)`
  (cards set aside join or leave the deck); `Hands.passSigned`; `HiddenHands.passOk`, `drawOk`, `openShown`.
  Needs the Fair Play service with migration 0013 (fairplay-service PR "Hidden hands extras").
- **vassal-module-core:** sync; core-rules "Hidden hands" mentions the extras. **cc-ue-core:** nothing required.

## v0.7.0: sealed, then revealed
- `vbase.sealed.Sealed`: secret simultaneous choices between computers (docs/sealed.md); on by default in games
  between people and in turn-based rooms (`TurnBased` turns it on).
- **vassal-module-core:** sync; core-rules gets "Sealed choices". A module with simultaneous secret choices (2nd Fleet's
  strategic air assignment) uses it.
- **cc-ue-core:** nothing required.

## v0.6.1: TurnBased.applying()
- `vbase.room.TurnBased.applying()`: true while commands from the room are being executed, so a module's listener
  (an Undo record) can tell the opponent's moves from its own player's without looking at the stack.
- **vassal-module-core:** sync. **cc-ue-core:** nothing required.

## v0.6.0: hidden hands
- `vbase.hands` (`Hands`, `HandService`, `HiddenHands`): cards dealt by the Fair Play service, locked to the seat that
  holds them (docs/hands.md). `Hands` and `HandService` are cc-ue-core's with the package changed.
- `vbase.room.Identity.local()`: this player's identity on this computer (TurnBased uses it too).
- **vassal-module-core:** sync; core-rules gets "Hidden hands" (games with private cards between computers).
- **cc-ue-core:** nothing required.

## v0.5.0: turn-based play on the server
- `vbase.room` (`TurnBased`, `RoomLink`, `LogTap`, `Frames`, `Identity`): games played turn by turn through the
  Fair Play service's rooms, carrying Vassal's own commands (docs/rooms.md). `RoomLink` is cc-ue-core's
  `ccue.vassal.RoomLink` with the package changed.
- `vbase.fair`: `FairPlay.useGame(id)` and `FairPlay.alsoSecure(...)` (a turn-based game shares its record and is always
  secured); `DiceService.Refused` can be made outside the package.
- `vbase.room.LogTap`: one hook on Vassal's logged commands for every user. A module that wraps BasicLogger's
  `logOutput` itself (Waterloo 200's Undo record) should listen here instead; an earlier wrapper keeps working.
- **vassal-module-core:** sync; core-rules gets "Turn-based play"; each module calls `TurnBased.start(host)` with whose
  decision comes next, and returns `TurnBased.status()` from its Discord host's `turnBased()`.
- **cc-ue-core:** nothing required.

## v0.4.0: Fair Play dice
- `vbase.fair` (`FairPlay`, `DiceService`, `Fair`, `Draws`): secured rolls from the Fair Play service in games between
  players, checked on every other computer; local rolls reported (docs/fair-play.md). Ported from cc-ue-core
  `ccue.engine.Fair`/`Draws` and `ccue.vassal.DiceService` (same service, signatures and draws).
- **vassal-module-core:** sync; core-rules gets "Fair Play dice"; each module calls `FairPlay.start(host)` and makes
  every roll through `FairPlay.roll(description, count, sides)`, sending `roll.command` with the step and marking the
  step revealed for Undo. Its label must be in the service's MODULES.
- **cc-ue-core:** nothing required.

## v0.3.0: Discord status
- `vbase.discord`: the player's Discord status for any module (docs/discord.md; Mark, 9 Dec 2026: multiplayer
  support, Discord integration included, in every module). The transport is cc-ue-core's `ccue.discord` with only the
  package changed; `DiscordStatus` is the generic glue (a small `Host`: name, picture key, turn text, bot, set-up).
- **vassal-module-core:** sync; core-rules gets "Discord status"; each module calls `DiscordStatus.start(host)` once and
  `changed()` when its turn or phase moves on, and has its picture uploaded to the "Vassal" Discord application.
  A module with its own copy (Waterloo 200's `waterloo200.discord`) drops it; the preference key and levels are the same,
  so players' settings carry over.
- **cc-ue-core:** nothing required; `ccue.discord` may later be replaced by `vbase.discord`.

## v0.2.0: undo and redo
- `vbase.undo` (`Undo`, `UndoRedo`, `Texts`, `VassalSteps`) and `vbase.ui.ReadableButton`: the C&C UE Undo and Redo
  standard for every module (docs/undo.md; Mark, 9 Dec 2026). Ported from cc-ue-core `ccue.engine.Undo`,
  `ccue.ui.UndoRedo` and `ReadableButton`, which keep working as they are.
- **vassal-module-core:** sync; core-rules gets the standard; each module conforms (its steps' side and reveals).
- **cc-ue-core:** nothing required; it may later call `vbase.undo` in place of its own copies.

## v0.1.1
- `vbase.vassalfix.DockName`: no Dock-name restart when the system property `vbase.test` is true. On a Mac with
  a display the restart halted the test process after its first check, and the run still ended "OK".
- **Both cores:** set `vbase.test=true` in the module test harness before the module loads (vassal-module-core
  `test/VassalTest.java`; cc-ue-core any test that loads a module in a Player, e.g. LoadCheck), and make the build
  fail when the tests' "ALL OK" line is missing.

## v0.1.0 (first release)
- `vbase.vassalfix`: the Vassal fixes, moved from vassal-module-core's `vmcore.vassalfix` (package renamed; the
  Dock-name preference key `vassalfix.dockName` is unchanged, so players' settings carry over; the restarted
  Player's mark is now `-Dvbase.dockNamed=1`).
- **vassal-module-core:** run `tools/sync-base.sh v0.1.0`, call `vbase.vassalfix.VassalFix.install` in place of
  `vmcore.vassalfix.VassalFix.install`, point `test/CheckVassalFix.java` at `vbase.vassalfix`.
- **cc-ue-core:** see the plan in docs/roadmap.md, step 2.
