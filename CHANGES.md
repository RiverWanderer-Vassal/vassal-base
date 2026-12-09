# Changes

What each release asks of the cores that copy it. Newest first.

## Unreleased
- `vbase.pending`: pending moves. Modules report waiting games (`Pending.report`), a game server
  (`Pending.server`) or a watched folder of move files (`Pending.watch`); the helper (`Install.ensure`) shows the
  count in the menu bar or tray, outside Vassal. No Vassal classes. See docs/pending-moves.md.
- **Both cores:** nothing yet. To take it up: a badge preference, `Install.ensure(true)` at load, and the family's
  sources.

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
