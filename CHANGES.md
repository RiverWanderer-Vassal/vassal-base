# Changes

What each release asks of the cores that copy it. Newest first.

## v0.1.0 (first release)
- `vbase.vassalfix`: the Vassal fixes, moved from vassal-module-core's `vmcore.vassalfix` (package renamed; the
  Dock-name preference key `vassalfix.dockName` is unchanged, so players' settings carry over; the restarted
  Player's mark is now `-Dvbase.dockNamed=1`).
- **vassal-module-core:** run `tools/sync-base.sh v0.1.0`, call `vbase.vassalfix.VassalFix.install` in place of
  `vmcore.vassalfix.VassalFix.install`, point `test/CheckVassalFix.java` at `vbase.vassalfix`.
- **cc-ue-core:** see the plan in docs/roadmap.md, step 2.
