# vassal-base: notes for Claude

Shared Vassal system and integration code for every module family (README.md). Public, LGPL 2.1. Owned by the
vassal-module-core thread of the Vassal Modules project; cc-ue-core asks for changes by pull request.

- Only what any Vassal module needs from Vassal or the services around it; never a game's or a family's rules.
  A module supplies its specifics through a small host interface or arguments.
- Stock Vassal 3.8.0 and later, `--release 11`, standard Java and Vassal's API only (`tools/jdk-check.sh`, `tools/deprecation-check.sh`).
- `./build.sh` must end `BUILD OK` (tests print `ALL OK`).
- Branch and pull request per change; merge your own once CI passes and there is no conflict. A release PR carries
  `Release: vX.Y.Z` in its description and an entry at the top of CHANGES.md (what each core must do); the merge tags it.
- The cores copy a release tag with `tools/sync-base.sh`, never `main`.
- Public repo: no secrets, no personal details, no publisher art or text.
- Write "Vassal", not "VASSAL", in prose.
