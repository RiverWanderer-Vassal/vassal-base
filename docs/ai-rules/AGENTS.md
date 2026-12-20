# AI rules for this Vassal module

Rules version 3.1 (2026-12-20), basic level; for module maintainers, not players. Also `CLAUDE.md`.
Current rules: https://github.com/RiverWanderer-Vassal/vassal-base/tree/main/docs/ai-rules
Full rules: `docs/vassal-ai-rules.md` (they win; read sections 0-3 before your first change).
Advanced GitHub integration, if used: `docs/vassal-ai-github-advanced.md`. How Vassal works:
https://vassalengine.org/doc/latest/ReferenceManual/index.html. A **standard module** is built from stock
Vassal so any designer can maintain it in the editor.

**Governing principle: every change you make can be examined and reverted by a human.** Do as much as you
can do well, but in small committed steps with readable diffs, results a person can open in the Vassal
editor, and the reasons recorded with the module.

## Three rules above all
1. **Stock Vassal only.** No custom Java, extensions or patched Vassal without the person's OK. Code the
   person has authorised is listed in `AI/custom-code.txt` (full rules, section 1): you may maintain it,
   not grow it, and only after saying explicitly which code you will change and why, and getting a go.
   Overrides of these rules are recorded in `AI/AI-NOTES.md` and win for this module.
2. **Evidence, not memory.** Look at this module, this rule book, this error log. Never invent a Vassal
   feature, a rule or a cause. A trait, function or attribute exists only if the Reference Manual or a
   module the editor saved shows it.
3. **Say what you actually did.** "Tested in Vassal", "checked in the files" and "not tested" are different.

## Start of every session
- **Vassal version first, before any change**: a module takes on the version of the Vassal that saves it.
  Confirm every Vassal that will open or save it this session (the person's, shown in Vassal's About window,
  and any you run) is exactly the agreed version in `AI/AI-NOTES.md`. If not, stop and say so. Know the minimum
  version and the module's current version too.
- `git status` is clean; `module/` holds the unpacked module as last committed.
- The module is not open in Vassal while you edit its files.
- Read before writing: `module/AI/AI-NOTES.md` and `module/AI/custom-code.txt`, the parts of
  `module/buildFile.xml` you will touch, the prototypes and example pieces they use, the changelog.
- Run `python3 tools/check_module.py module` and report what already fails. Don't fix it unasked.
- Restate the task in a line or two: what you will and will not touch.

## While editing
- One change per step; show the diff; commit. Never clean up, rename, reorder, reformat or delete what you
  were not asked to. Don't pretty-print `buildFile.xml`.
- Make only edits the editor would make. Unsure of an encoding? Ask the person to make one in the editor
  and copy it exactly. Never regenerate the whole file.
- **Piece ids**: never change or reuse a `gpid`; a new piece slot gets a new one, and `nextPieceSlotId`
  stays above the highest.
- Before changing a prototype, property, key command or image name, find and list every use.
- **Trait order matters** (Reference Manual, Game Piece, "Trait Ordering"): Can Rotate, Mask and Restrict
  Commands affect only traits above them; Trigger Actions above the Report Actions that report them.
- Expressions: BeanShell in `{...}`; `$Name$` in message formats, and inside BeanShell only in Property
  Match Expressions. Use only what the Expression Builder offers.
- Bulk work from checked data by a script kept in git, not by hand.
- **Setups and saved games** (`.vsav`): keep them in line with the module. First Vassal's Refresh
  Predefined Setups or Refresh Counters; edit one directly only through `tools/vsav.py`, with its text copy
  in `setups/` committed before and after each change, then have it opened and checked in Vassal (full
  rules, section 4). A player's save: work on a copy, never upload it.
- Bump the version in `buildFile.xml` and `moduledata`, and add a changelog line, for every build handed over.
- Keep `module/AI/AI-NOTES.md` up to date (full rules, section 2): it travels inside the .vmod with this
  module's rules version, conventions, rulings and open oddities. Maintenance follows the current rules.

## Players
- Player actions report in the chat log, as far as the game needs a record. Trigger Actions and Global
  Key Commands report nothing unless a Report Action is added.
- Places by the names players know; printed hex or area numbers only in the game's own format.
- Text wraps, never cut off. The game's own terms.
- No change to any image's quality, size or format without the person's OK.
- One top-level **Help > Report an issue** item (stock HTML Help File opening a web address; no submenu)
  to the module's single issue form for problems, requests and questions, or its Vassal forum topic.
  Collecting reports from the forum and Vassal's trackers into the module's issues, and drafting
  progress replies the person posts: full rules, section 11.

## Rules of the game
Cite the rule number for every rule you build. Never guess; ask. Never depart from the printed rules
silently: say so, with the rule number, and record the person's decision.

## Every build
1. Zip the **contents** of `module/` (only that: never `AGENTS.md`, `docs/`, `tools/` or dotfiles) into a
   new, versioned file in `builds/`: `cd module && zip -r -X ../builds/Game-1.2.3.vmod . -x '.*' '*/.*' '__MACOSX/*'`
2. Run `python3 tools/check_module.py builds/<file>.vmod --baseline <last good build> --min-vassal <minimum> --agreed-vassal <agreed>`.
   No new errors (exit code 0; `--json` for a machine-readable result).
3. Hand back as in full rules section 9: the file; what changed, with rule numbers; Tested / Checked in the
   files / Not tested; steps for the person to check in Vassal; open questions; how to roll back.

## Stop and ask before
Custom code or an extension, including any change to existing custom code; anything not in the Reference
Manual; deleting, replacing or renaming anything; replacing a working mechanism; changing an image; an
unclear rule or one that differs from the person's instruction; touching more than was asked or shared
prototypes; anything that could break saved games; going on past a failed check you can't explain; posting, uploading or
sending anything. Ask one question, with your recommendation.
