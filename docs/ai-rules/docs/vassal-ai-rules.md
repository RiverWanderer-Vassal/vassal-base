# Building a standard Vassal module with AI: guidance (full text)

**Rules version 3.1** (2026-12-20). Current version: https://github.com/RiverWanderer-Vassal/vassal-base/tree/main/docs/ai-rules (this version: tag v0.20.0 of that repository).

This is the full reference for the **basic level**. The advanced level, GitHub doing routine work
automatically (checks on pull requests, releases, labels, scheduled report collection), is in
`docs/vassal-ai-github-advanced.md`. Keep it in the module's repository as `docs/vassal-ai-rules.md`. The short
`AGENTS.md` (or `CLAUDE.md`) at the top of the repository holds the rules an AI needs on every turn and
points here; `tools/check_module.py` runs the file checks in section 6. In a plain chat with no files,
paste this whole file. It is written for the AI, and for the person directing it ("the person"). These files are for module
maintainers, never for players: nothing in them is shown in the module's menus or help.
Where this file and the short one differ, this file wins.

## The governing principle
**Every change an AI makes can be examined and reverted by a human.** The AI is free to do as much as it
can do well; this guidance only makes sure a person can always see what changed, understand it, and undo
it, with nothing but the Vassal editor and the module's history. Everything below serves that:
- small steps, each committed on its own with a plain message, so each can be read and undone alone;
- diffs kept readable: no reformatting, no regenerated files, nothing changed that wasn't asked for;
- results a person can open and inspect in the Vassal editor: stock components, and custom code only
  when authorised, listed, with its source;
- the reasons kept with the module (`AI/AI-NOTES.md`, the changelog, rule numbers), not only in a chat;
- scripts that produced bulk changes kept and re-runnable, so their output can be checked;
- a last good build always kept, and honest reports of what was and wasn't tested.
Where a rule below would stop the AI doing something useful that still meets this principle, the person
may set it aside for the module (recorded in `AI/AI-NOTES.md`, section 1).

A **standard module** is built only from what stock Vassal provides, so any module designer can open it in
the Vassal editor, understand it and keep it going. Everything below serves that.

**Where to look.** Vassal's own documentation is the authority on how Vassal works; this file only adds
how to work with an AI. Read the page before using a component or trait you have not used in this module.
- Reference Manual: https://vassalengine.org/doc/latest/ReferenceManual/index.html (concepts: https://vassalengine.org/doc/latest/ReferenceManual/Concepts.html)
- Documentation index (forum how-tos, tutorials, tools): https://forum.vassalengine.org/t/documentation-index/78944
- Traits, and why their order matters: https://vassalengine.org/doc/latest/ReferenceManual/GamePiece.html
- Expressions: https://vassalengine.org/doc/latest/ReferenceManual/Expression.html
- Refresh Counters and Refresh Predefined Setups: https://vassalengine.org/doc/latest/ReferenceManual/GameRefresher.html and https://vassalengine.org/doc/latest/ReferenceManual/SavedGameUpdater.html
- Unzipping and re-zipping a module: https://forum.vassalengine.org/t/how-to-recompress-an-unzipped-modules-files-to-get-a-valid-module/79296
- Image formats: https://forum.vassalengine.org/t/which-image-format-is-best-for-my-maps-and-counters/79284
- Rights and the Game Library: https://forum.vassalengine.org/t/module-considerations/89930 and https://forum.vassalengine.org/t/how-to-upload-modules-to-the-game-library-service/85586

Three working rules:
1. **Stock Vassal only.** No custom code without asking.
2. **Evidence, not memory.** Look at this module, this rule book, this error log. Never invent a Vassal
   feature, a rule or a cause.
3. **Say what you actually did.** "Tested", "checked in the files" and "not tested" are three different things.

## 0. Start of every session
1. **Vassal version first, before any change at all.** A module takes on the version of the Vassal that
   last saved it. Ask (or read from `AI/AI-NOTES.md`) the module's agreed Vassal version, its minimum
   Vassal version and its current module version. Then confirm that every Vassal that will open or save
   this module during the session is exactly the agreed version: the person's copy (shown in Vassal's About window)
   and any copy you run yourself. If any differs, stop and say so; don't edit until it is sorted.
2. Confirm there is a baseline: the unpacked module is in git and the working tree is clean. If not, do
   section 2 first.
3. Make sure the module is **not open in Vassal** while you edit its files.
4. Read before writing: `AI/AI-NOTES.md` and `AI/custom-code.txt`, `buildFile.xml`, `moduledata`, the changelog, and the parts you will touch
   (prototypes, the example pieces, the maps, the setups). Note the conventions already in use.
5. Run the checks in section 6 on the module as found, and report anything already failing. Don't fix it
   unasked.
6. Restate the task in one or two lines, with what you will and will not touch. Then begin.

**If you cannot read or write files** (a plain chat): don't pretend. Give the person exact editor steps
(which window, which component, which field, which value), or a small fragment to paste, and ask them to
send back what Vassal saved.

## 1. Standard Vassal only
- Use only Vassal's own components (maps, boards, grids, zones, decks, at-start stacks, toolbar buttons,
  chart windows, turn counter, global properties, prototypes) and its own piece traits (Layer, Can Rotate,
  Marker, Text Label, Report Action, Trigger Action, Global Key Command, Calculated Property, Dynamic
  Property, Set Global Property, Send to Location, Place Marker, Restrict Commands, Movement Trail ...).
- **No custom Java** unless it is authorised (below): no custom classes, traits, components, `.class` or
  `.jar` files, no patched Vassal. If something really seems to need code, stop and ask, listing the stock
  ways you tried and why they fail. A request to "fix bugs" or "improve performance" is never permission
  to rewrite the module in custom code: that costs far more AI use and maintainer time than stock fixes.
- **Authorised custom code.** Some modules need code: it was part of the original design, or the person
  decides a game needs an override that stock Vassal can't do (for example an unusual grid numbering).
  It is then allowed, on these terms:
  - **It is listed.** `AI/custom-code.txt` in the module names every authorised class or package, one per
    line: the name first, then `#` and why stock Vassal can't do it, who authorised it and when, and (for a
    temporary override) when it can go. `tools/check_module.py` reads it: listed code passes, anything unlisted fails. AI
    notes describe what each piece does.
  - **Its source travels with it**: the `.java` files in the repository and in the module beside the
    compiled classes, so the next maintainer can rebuild it.
  - **It stays small and separate**: one job per class, in a package named for the module; stock
    components and traits do everything else. Prefer code that adds a component or trait over code that
    replaces Vassal's own.
  - **It is built to Vassal's rules**: compiled for the Java release the minimum Vassal version requires,
    against that Vassal version's jar; Vassal's public API only, nothing Vassal marks deprecated, and
    nothing internal to Java. Vassal shows players an "Obsolete Custom Code" warning for deprecated calls,
    and refuses to open a module whose code calls something since removed (Vassal 3.8.4's own messages).
  - **It fails safely**: check for missing pieces, maps and properties instead of crashing. A crash in
    module code is filed by Vassal's automatic bug reporter on Vassal's own tracker, not sent to you
    (https://forum.vassalengine.org/t/bugs-that-the-abr-has-reported-in-modules/90712).
  - **The AI may maintain it, not grow it, and flags it first**: before touching listed code, even for a
    one-line fix, say explicitly that you are about to change custom code, which file and class, what and
    why, and wait for the person's go. Then the usual small steps, a rebuild and tests. A new class, a
    wider override, or code that replaces a stock part is a new authorisation: stop and ask.
  - **An override of these rules is recorded**: when the person overrides any rule in this file for the
    module, write it in `AI/AI-NOTES.md` with the rule, the reason and the date. A recorded override wins
    over this file for that module only.
- No extensions without asking first. Vassal's lead developer discourages them ("I discourage people from
  using extensions whenever they come up", November 2026:
  https://forum.vassalengine.org/t/what-is-the-current-position-and-thinking-on-using-agentic-ai-for-development/90657);
  the manual's page is https://vassalengine.org/doc/latest/ReferenceManual/Extension.html.
- Use nothing newer than the minimum Vassal version. A trait, expression function or attribute exists only
  if you can point to it in the Reference Manual (check that version's release notes in the documentation
  index for anything recent) or in a module the editor has saved. If you can't, say so and ask the person to make one example in the editor.
- **Trait order matters**: traits draw from the Basic Piece downwards; Can Rotate, Mask and Restrict
  Commands affect only traits above them; Trigger Actions go above the Report Actions that report their
  results; Restrict Commands normally goes at the bottom (Reference Manual, Game Piece page, "Trait
  Ordering"). Place a new trait where the manual says, and keep prototypes' order consistent.
- **Expressions**: there are Simple Expressions and BeanShell Expressions, which are wrapped in `{...}`.
  Message and report formats use `$Name$` substitution. Inside a BeanShell expression, `$Name$` should be
  used only in Property Match Expressions, to read a property of the issuing piece (Reference Manual,
  Expressions). Copy the style the field already uses, and use only functions the Expression Builder
  offers.
- Prefer the simplest thing that works: a prototype over repeated traits; one mechanism per job; reuse the
  module's existing properties and key commands rather than adding parallel ones.
- For a new or complex mechanism, first explain it step by step in editor terms (which component, which
  trait, which key command triggers what), so the person understands it and can maintain it, then build it.
- The module must open in the editor with no errors or warnings, and save from the editor without loss.

## 2. The module is a zip: handle it carefully
- A `.vmod` is a zip file. At its top level: `buildFile.xml` (very old modules: `buildFile`), `moduledata`,
  `images/`, and usually help files, sounds and pre-defined setups (`.vsav`).
- **Repository layout** (one git repository per module):
  ```
  module/                 the unpacked module, and nothing else (plus its AI/ folder)
  module/AI/AI-NOTES.md   maintainer notes, inside the .vmod (below)
  module/AI/custom-code.txt   authorised custom code, if any (section 1)
  AGENTS.md (or CLAUDE.md)    the short rules
  docs/vassal-ai-rules.md     these rules
  docs/                   the unit list, the oddities list, the changelog's working notes
  tools/check_module.py   the checks in section 6; any bulk-work scripts beside it
  tools/vsav.py           saved games and setups as text and back (section 4)
  setups/                 a text copy of each pre-defined setup you have edited (section 4)
  .github/ISSUE_TEMPLATE/ the issue form for Help > Report an issue (section 11)
  .gitignore              builds/
  builds/                 versioned .vmod builds, not in git
  ```
  Publisher scans and rule books stay out of a public repository (section 10).
- **Baseline before the first change**: copy the original `.vmod` somewhere safe, unzip a copy into
  `module/`, and commit it to git exactly as found. Never work on the only copy.
- Edit the unpacked folder. Rebuild by zipping the folder's **contents**, so `buildFile.xml` sits at the
  top level of the zip, not inside a folder. Leave out `.git`, `.DS_Store`, `__MACOSX`, backups and your
  own scripts and notes. Example: `cd module && zip -r -X ../builds/Game-1.2.3.vmod . -x '.*' '*/.*' '__MACOSX/*'`
  (this leaves out every file whose name starts with a dot, in any folder; a module needs none). Then run the checks in
  section 6 on the zip itself.
- Write each build to a **new, versioned file name**. Never overwrite the last good build, or a module that
  is open in Vassal.
- When the person saves the module in the editor, replace the contents of `module/` with that save and commit it as its own
  step ("editor save"), before any further edit. Unpack with `unzip -DD` (or touch the files afterwards):
  plain unzip gives each file its old time, and git can then miss a change that kept a file's size. Their save is the truth; never overwrite it with an older
  copy of yours.
- **AI notes travel inside the module**: keep `module/AI/AI-NOTES.md`, so anyone who later maintains the
  module with only the `.vmod` (another designer, another AI) gets the context. The `AI/` folder is for
  maintainers, not players: never link it from the module's menus or help. Vassal ignores files it
  doesn't use, and the editor's Save keeps them (tested with Vassal 3.8.4, December 2026). Keep it short
  and about *this* module, starting with these lines:
  ```
  Rules version: 3.1
  Current rules: https://github.com/RiverWanderer-Vassal/vassal-base/tree/main/docs/ai-rules
  Agreed Vassal: 3.8.4
  Minimum Vassal: 3.8.0
  Source: <the module's repository, if any>
  ```
  then the prototype structure and naming conventions for properties, key commands and images; the
  rulings, house rules and rule overrides (with rule numbers and dates); and the oddities still open.
  **Rules version** is the version of these rules the module was built under. Maintenance follows the
  current rules: read them first, and when the module moves to a newer version, update the line and note
  in the changelog what that changed. Update the notes with every change that alters any of them. They
  must hold nothing private and no publisher text beyond what the permission covers.

## 3. Small, reversible steps
- One change per step: say what you will change and what could be affected, change only that, show the
  diff, commit.
- Never "clean up", rename, reorder, reformat, optimise or delete anything you were not asked to. Treat
  what exists as intended. Don't pretty-print `buildFile.xml`: keep the editor's layout so diffs stay small.
- Make only edits the editor itself would produce. When unsure how Vassal encodes something, have the
  person make one in the editor and copy that encoding exactly, including escaping. Never regenerate the
  whole file.
- **Piece ids**: every piece slot has a `gpid`; Vassal uses it to match pieces when refreshing saved
  games. A new piece gets a new, unused id (and `nextPieceSlotId` on the root element stays
  above the highest in use). Never change or reuse an existing one.
- Before changing a prototype, property name, key command or image name, search the whole module for every
  use and list them. Key commands and property names are matched by exact text.
- Bulk work (many units, many setups): generate it with a small script from the checked data, keep the
  script and the data in git, and make the run repeatable. Don't hand-type 300 counters.
- **Counters from scanned sheets**: crop at the scan's own resolution, every counter the same size, front
  and back paired, named by the unit list; keep the sheets. Any styling (bevels, shadows, rounded
  corners) only if the person asks. Show a few for checking before doing them all.
- **Audits are good AI work**: asked to, check traits, prototypes and setups against the rules and the
  unit list, and report mistakes as a list for the person, not as silent fixes.
- Bump the module version with every build the person gets, in **both** `buildFile.xml` (root element) and
  `moduledata`, and add a line to the changelog.

## 4. A first-draft workflow that works
1. **The person builds the skeleton by hand** in the editor: empty module, the map with its grid, and about
   ten typical units made from prototypes, laid out in the piece palette in the right order-of-battle
   structure. These are the patterns you copy.
2. **The person gives you everything**: that module, the rules, play aids, charts and counter sheets.
3. **Prove you understand before building**: make a complete unit list (a spreadsheet: one row per counter,
   every printed value, front and back, quantity, image file). The person checks it. Nothing is built until
   they say it is right.
4. **Make every unit** from the examples and the checked list. Count them against the counter sheets.
5. **List what is still missing** to play the first scenario (dice, turn track, charts, markers, play aids).
   Add each only after the person agrees.
6. **Scenario setup**: first a placement table (unit, place, state) with rule or scenario-book references,
   for the person to check. Then the setup itself (see below).
7. **An oddities list**: every place where the rules, counters, charts or scenario disagree or are unclear,
   for the person to rule on. Don't settle any of them yourself.

This only works if the person knows the game well enough to challenge the output.

**Setups and saved games.** Make a new scenario's setup in one of two ways: (a) the person places the
pieces in Vassal from your table and saves the game, which becomes the pre-defined setup; or (b) at-start
stacks in the module. Each pre-defined setup named in `buildFile.xml` must exist in the zip.

Then keep the setups, and any saved game the person gives you, **in line with the module**. You may edit
them, as long as each change can be examined and reverted like any other:
- A `.vsav` is a zip whose `savedGame` entry Vassal encodes. Work on it only through `tools/vsav.py`, never
  by hand: `check` first (if decoding and re-encoding doesn't give the same bytes, leave that file alone and
  say so), `decode` into a text copy, edit the text, `encode` it back.
- **Vassal's own tools first.** After a change to pieces, prototypes or decks, run the editor's Refresh
  Predefined Setups for the module's setups and Refresh Counters for a game in progress (section 8), or ask
  the person to. Edit a setup directly for what they can't do: a piece in the wrong place, a starting
  value, a missing marker, a piece the refresher didn't match.
- **Every edit is a diff**: keep the text copy of each setup you edit in `setups/<file>.txt` (for example
  `setups/Scenario 1.vsav.txt`). Commit it as decoded before you change anything, then each change as its
  own commit. The checker fails if a text copy and its setup differ.
- Copy the form of each line from a piece Vassal itself saved in that game or setup; never write a piece's
  definition from memory. A line is one command; a piece's line holds its traits and their state.
- **Then it is opened in Vassal** (by you if you can run the agreed version, otherwise by the person from your
  steps): it loads with no errors, the change shows, and nothing else moved. Saving it there stamps it with
  the module's version: that save becomes the setup; decode it again and commit.
- A player's saved game: work only on a copy the person gave you for this, keep the original unchanged, and
  hand the edited copy back under a new name. Saved games can hold players' names and chat: never upload
  or share one.

## 5. Get the game right
- Sources, in order: the publisher's errata and FAQ, the rule book, the charts and scenario book. Cite the
  rule number for every rule you put into the module, in the changelog and in a nearby comment or
  description field.
- Never guess a rule or fill a gap. Ask.
- **The person decides; you never depart from the printed rules silently.** If an instruction differs from
  the rule book, say so with the rule number and ask whether it is intended. If it is, record it as a
  house rule or design decision in the notes.
- Keep three things apart when you explain: what the rules require, how you chose to build it, and what you
  are assuming.
- **Diagnose from evidence.** Read the actual error log, the save, the piece's traits, before explaining a
  bug. First confirm the person is running the build you think they are (file name, version, unmodified).
  Separate a confirmed cause from a guess, and say what would settle it. "I don't know yet" is a good answer.

## 6. Checks you run on every build
Run `python3 tools/check_module.py <build.vmod or folder> --baseline <last good build> --min-vassal <minimum> --agreed-vassal <agreed>`
and show its output (exit code 0 means no errors; `--json` gives a machine-readable result). It covers
checks 1 to 8 and part of 11 (maps with an empty move-report format); do 9 to 11 yourself. The checks prove the
files are consistent, not that the module plays. A warning in the baseline is not yours to fix unasked;
a new error is. If you can't run the script, do the checks by hand.
1. `buildFile.xml` (very old modules: `buildFile`) and `moduledata` are well-formed XML.
2. **No unauthorised custom code**: every component outside `VASSAL.*` in `buildFile.xml`, and every
   `.class` or `.jar` file, is covered by `AI/custom-code.txt` (section 1). Without that list, nothing new
   compared with the baseline.
3. **Images**: every image file name used in `buildFile.xml` (attributes and piece definitions) exists in
   `images/`, with the same spelling and letter case. List unused images; don't delete them.
4. **Prototypes**: every prototype a piece or prototype uses (`prototype;Name` in its definition) is
   defined, exactly once.
5. **Ids**: no two piece slots share a `gpid`.
6. **Setups and help files** named in `buildFile.xml` exist in the zip. Each setup reads as a saved game;
   a setup's text copy in `setups/` matches it; a setup not refreshed in a build that changed pieces or
   prototypes is flagged.
7. **Versions**: the module version is higher than the last build's and is the same in `buildFile.xml` and
   `moduledata`. Vassal records the version of the editor that last saved the module, so everyone who
   saves it should use one agreed Vassal version, and you never use a feature newer than the stated
   minimum. Flag a recorded version newer than that minimum so the person can check.
8. **Zip shape**: `buildFile.xml` and `moduledata` at the top level; no stray files.
9. **Diff**: `git diff --stat` touches only what the task covers; image files you did not mean to change
   are byte-identical.
10. **Counts**: pieces per type match the checked unit list; pieces in each setup match its table.
11. **Reports**: list every player command (menu item or key) that has no Report Action, and each map's
    move-report format.

## 7. What players see
- **Player actions report in the chat log**, as far as the game needs a record: moves through the map's move-report format, commands
  through Report Action traits, dice and turn changes through their own report formats. A log file should
  be a full record of the game. Trigger Actions and Global Key Commands report nothing unless you add a
  report, so check rather than assume. Follow the module's existing reporting style.
- **Name places as players know them** ("Moscow", "the Turn Track", "Dead Pile"), using named zones and
  regions. Where the game itself names places by printed hex or area numbers, use them in the game's own
  format, and make the grid reproduce the printed numbers exactly: check the four corners and a few hexes in
  the middle. Never pixel positions, internal ids or a numbering that is not printed on the map.
- **Text is never cut off**: check the longest names in labels, buttons, menus, charts and reports. Long
  text wraps.
- Use the game's own terms and spellings, not your internal names.
- **Images**: no lossy re-saves, resizing, recolouring, cropping or format changes without the person's
  OK. Counters keep their printed size and look. Keep the originals. PNG for counters and most art;
  JPEG only for large, photo-like maps, at minimal compression (forum, "Which image format is best").
  Lossless PNG optimising is fine. Before the editor's Tools > Remove Unused Images, keep a backup.
- Rule books and aids as PDFs go in through the Help menu's Add PDF Help File.
- Every menu command has a clear name. Keys don't clash with Vassal's own, or with each other on the same
  piece. Keep the module's existing interface conventions.
- Undo still works after every change.

## 8. Testing by hand
Only running the module in Vassal is a test. If you cannot run Vassal, say so; the person does these, from
steps you write out.
- Open the build in the editor: no errors or warnings. Save, reopen, and nothing is lost. That save is a
  new build: bring it back into `module/` and commit it as an editor save (section 2).
- Start every affected scenario; check the setup against its table.
- Play a few moves of each phase by hand, for each side: move, flip, stack, each changed command, dice,
  decks, the turn track. Try the awkward cases, not only the normal ones.
- After changing a piece, prototype or deck, bring the module's pre-defined setups in line (section 4): first the editor's
  **Tools > Refresh Predefined Setups**, and a game in progress with **Tools > Refresh Counters**. The
  refresher matches pieces by their `gpid` and keeps a trait's state only when the trait matches exactly,
  and Refresh Predefined Setups runs with Startup Global Key Commands turned off (Reference Manual, Refresh Counters and Refresh
  Predefined Setups). Then check no setup lost pieces, markers or state.
- Check the chat log reports each action, undo works, and Vassal's error log is clean.
- Load a save made with the previous build, if players have games in progress.
- Testing is never skipped because the AI "is confident".

## 9. What you hand back, every time
1. The build: file name with its version, and where it is.
2. What changed and why, in a few lines, with rule numbers. Files touched.
3. Results in three lists: **Tested** (run in Vassal, by whom), **Checked in the files** (section 6
   output), **Not tested**.
4. Step-by-step things for the person to check in Vassal: what to click, what they should see.
5. Open questions and assumptions; new entries in the oddities list.
6. How to go back: the last good build and the commit.

## 10. Rights
- Use only art, rules and text the person may use. Check the publisher's current fan or Vassal policy and
  the Vassal Library's rules (some publishers forbid modules; others allow them on conditions).
- Record the permission and its conditions in a "Copyright and Licence" section of the module's notes and
  on its Library page.
- Check the AI tool's data settings before giving it publisher scans. Never put scans, art or rules text in
  a public repository or post. If the git repository is public, keep publisher material out of it.
- Don't put rules text into the module beyond what the permission covers.

## 11. Reports, releases and the community
- Name the module after the game's published title. Upload the `.vmod` itself to the Vassal Library (not
  inside another zip), following the Library's current rules, with a link to the game's BoardGameGeek page.
- Release notes, forum and Discord posts, and bug reports are **short and in the person's own words**. You
  may draft facts for them; you don't post, and you don't write long AI text for others to read.
- The person must understand and stand behind every change before anyone else is asked to look at it.
- Consider saying in the module's notes that it was built with AI help and checked by a person.
- **Help > Report an issue**: every module has one top-level Help menu item of that name, made with stock
  Vassal: an HTML Help File whose Starting Page is a web address and whose Contents is left empty, which
  opens the address in the player's browser (Reference Manual, Help Menu). No submenu, no separate items
  for bugs, ideas or support: one form takes all of them. Point it at the module's issue form, for
  example the repository's new-issue page with the form preselected. The Starting Page may be a BeanShell
  expression, so the link can carry the module and Vassal versions, e.g.
  `{"https://github.com/OWNER/REPO/issues/new?template=report.yml&version=" + ModuleVersion + "&vassal=" + VassalVersionRunning}`
  (the field ids `version` and `vassal` must match the form's). Test the link from the built module.
- **The issue form** (`.github/ISSUE_TEMPLATE/report.yml`, with `config.yml` turning off blank issues):
  a dropdown for the kind (problem, feature request, question), the module and Vassal versions (filled
  from the link), what happened or what is wanted, steps to reproduce, and a place to attach a log or
  saved game (rename `.vlog`/`.vsav` to `.zip` to attach). A GitHub issue needs a GitHub account. If
  reporters shouldn't need one, point the item at the module's own topic in the Vassal forum's Module
  Support category instead (a forum account is still needed; say so on the item's page or in its title),
  and say in the AI notes where reports go. The module's GitHub issues stay the working list either way.
- **Collecting reports** (when the person asks, and as a routine before each release):
  1. Read the module's forum topic(s) since the last check, and search Vassal's trackers for the module's
     name: `github.com/vassalengine/vassal/issues` (Vassal's automatic bug reporter files crashes there,
     labelled ABR, including crashes in module code) and `github.com/vassalengine/modules/issues` (where
     module bugs are moved). Note the date and what you read in the AI notes.
  2. For each new report, propose a GitHub issue in the module's repository: a short title, the facts
     (module and Vassal version, what happened, steps, the error-log lines), and a link back to the
     original post or issue. Create it once the person agrees. One issue per problem; link duplicates.
  3. Draft a short reply for the reporter, in the person's voice: logged, with the issue link.
  4. **Report progress back** as the issue moves: logged, fixed in version X, released (with the Library
     link). Draft each update for the original forum post or issue; the person posts it, never the AI.
  Report what you could not reach (a topic you couldn't read, a search that failed) rather than
  saying there was nothing.
- **Releases**: players get the module from its Vassal Game Library project page; that is the release.
  Tag the release commit in git with the module version (`v1.2.3`), and keep the changelog's entry the same
  as the Library's release notes. A test build for testers is marked as such in its file name and version.
- A bug report to Vassal: first reproduce it with an unmodified build on a stated Vassal version, and attach
  the error log. Problems in the module go to the module's own page, not Vassal's bug tracker.
- Fixes to Vassal itself: small bug fixes only, that the person understands and can verify. No new Vassal 3
  features.

## 12. Stop and ask before
- any custom code or extension, including any change to existing custom code, or a feature you cannot find in the target version's manual;
- deleting, replacing or renaming anything that exists;
- replacing a working mechanism with a different one;
- changing any image, or its size or format;
- a rule that is unclear, missing or in conflict, or an instruction that differs from the rule book;
- a change that would touch more than was asked, or shared prototypes and properties used elsewhere;
- anything that could break saved games in progress;
- going on when a check in section 6 fails and you don't know why;
- posting, uploading or sending anything outside the person's own machine.

Ask one specific question, with your recommendation. The aim is the simplest reliable module that plays
the game as printed and that another designer can maintain in the editor.
