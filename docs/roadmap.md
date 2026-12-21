# Roadmap

Mark, 8 Dec 2026: a fundamental core for Vassal module design that both module families can build on, "mainly for
Vassal system and integration features". Public, LGPL (as Vassal).

## The rule
vassal-base holds what any Vassal module needs from Vassal and from the services around it. It never holds game or
family rules: a module supplies its name, label, log folder, service address and texts through a small host
interface. Each core keeps the rest: vassal-module-core the buildFile generator and module template, cc-ue-core
the C&C engine, seats, Fair Play dice, AI, film and the C&C screen standards.

## Steps (each one a release here and a bump in each core, never a big switch)
1. **Vassal fixes** (v0.1.0): About placement and box, Vassal Engine badge, Mac Dock icon and name. vassal-module-core
   takes it in first; its modules sync with no code change.
2. **cc-ue-core takes it in** (not done: as of 2026-12-21 cc-ue-core copies no vassal-base code and ports changes
   by hand): `tools/sync-base.sh <tag> base` copies it into cc-ue-core's `base/`, built in with
   the rest, so C&C games get it through their existing core pin. `ccue.vassal.ModuleAbout` and `DockIcon` call
   `vbase.vassalfix` and keep their names, so no game code changes at first.
3. **Game logs:** the log folder, file names, chat capture and save on close (both cores have them now: take the
   better of each, keep both families' folder choices as host settings).
4. **Reports:** the report service client (no GitHub account), Report an issue, test report on close or crash,
   once per game (cc-ue-core's are the more complete).
5. **Discord status transport, module update check**, then the shared rules text for Vassal and the services.

## Multiplayer (Mark, 9 Dec 2026: "Adopt multiplayer support (fairplay, play by turn, discord integration etc) for core
and all vassal modules")
Taken ahead of steps 3 to 5, from the C&C UE modules, each its own release:
- **Discord status** (`vbase.discord`, v0.3.0).
- **Fair Play dice** (`vbase.fair`, v0.4.0): secured rolls from the Fair Play service, signed and checked on every computer.
- **Turn-based play on the server** (`vbase.room`, v0.5.0): the game's moves kept in a room on the service, opened from the
  server with no file to swap, live when both are in, Discord notes when it is your move, move timers; feeds the
  pending-moves badge (`vbase.pending`).
- **Hidden hands** (`vbase.hands`): done in v0.6.0 (docs/hands.md).
