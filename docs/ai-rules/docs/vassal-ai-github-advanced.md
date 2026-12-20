# Building a standard Vassal module with AI: advanced GitHub integration (guidance)

**Rules version 3.1** (2026-12-20), the same version as the basic rules. Current version: https://github.com/RiverWanderer-Vassal/vassal-base/tree/main/docs/ai-rules. For module maintainers, not
players.

The basic rules (`docs/vassal-ai-rules.md`, with `AGENTS.md`) are enough for any module: a git
repository, checks run by hand, one Help > Report an issue item, reports collected when asked. This
document is the **advanced level**: GitHub doing the routine work automatically. Each part stands alone;
adopt any of them. The basic rules still apply in full, and the person still decides and posts.

## A1. Checks on every pull request
- `.github/workflows/check.yml` (in this bundle) zips `module/` the way the basic rules say and runs
  `tools/check_module.py` on it, with the `main` branch's module as the baseline. A pull request with an
  error can't be merged once the person makes the check required (repository Settings > Branches).
- The AI works on a branch, opens a pull request with the hand-back of basic section 9 as its
  description, and waits for the check. It merges only if the person has said it may; otherwise the
  person merges.
- Keep it to the file checks: Vassal itself does not run in the workflow, so a green check means
  "consistent files", never "tested".

## A2. Releases
- The version lives in `buildFile.xml` and `moduledata` (basic section 3). A release is a git tag
  `v<module version>` on the merged commit, made when the person says "release".
- `.github/workflows/release.yml` (in this bundle) runs on that tag: it builds the `.vmod` under its
  versioned name, runs the checks, refuses if the tag and the module version differ, and creates a
  GitHub release with the changelog entry as its notes and the `.vmod` attached.
- **The Vassal Game Library is still the release players use.** It has no upload automation here: the
  person uploads the same `.vmod` with the same notes, following the Library's upload guide
  (https://forum.vassalengine.org/t/how-to-upload-modules-to-the-game-library-service/85586). The AI
  gives a checklist: file, version, notes, the project page's Copyright and Licence section still true.
- The workflow can also be run by hand (Actions > Release > Run workflow, with the tag): it then tags the
  commit itself. Use this where tags can't be pushed.
- A test build for testers: tag `v<version>-test`; the workflow marks it as a pre-release. Never upload
  a test build to the Library.

## A3. Labels and triage
- One issue form takes everything (basic section 11). Labels sort it:
  - kind: `bug`, `feature`, `question` (set from the form's first answer by `.github/workflows/label.yml`)
  - source: `from-forum`, `from-vassal-tracker` (ABR crashes), `from-player` (the form)
  - state: `needs-info`, `confirmed`, `fixed` (in the next build), `released`, `duplicate`, `wontfix`
- Labels are made once: the AI may run `gh label create` for each when the person sets this up.
- Triage, by the AI on request: read each new issue, ask for what is missing (as a draft for the person,
  or a comment if the person allows the AI to comment), add labels, link duplicates, and say which rule
  number a rules question turns on. Close only with the person's OK.
- A fix's pull request says `Fixes #N`; when the release goes out, each fixed issue gets `released` and
  a comment naming the version and the Library link. The AI drafts the matching reply for any forum post
  the issue came from (basic section 11, step 4).

## A4. Scheduled report collection
- `.github/workflows/collect.yml` (in this bundle) runs weekly. It searches Vassal's trackers
  (`vassalengine/vassal` and `vassalengine/modules`) for the module's name and reads the module's forum
  topic through the forum's public JSON (`https://forum.vassalengine.org/t/<topic id>.json`), then opens
  or updates one issue, "Reports to review", listing anything new since the last run with links.
- It only reads and lists. Turning a report into an issue, and every reply on the forum, stays with the
  person (with the AI drafting), as in the basic rules.
- Set the module name and forum topic id at the top of the workflow. It needs no secrets: GitHub's own
  token reads public trackers and writes this repository's issues.

## A5. Reports without a GitHub account (needs a server and custom code)
GitHub issues need a GitHub account, and the forum needs a forum account. A module can let any player
report from inside Vassal with neither, but only with **authorised custom code** (basic section 1) and a
small web service. One working setup, in outline:
- **In the module**: Help > Report an issue opens a small form (custom code) for the description, kind
  and optional contact; it attaches the module and Vassal versions, the game's chat log and, after a
  crash, the error trace. A test build can also offer to send a report when a game is closed.
- **The relay**: a small web service (for example a serverless worker) accepts the report, checks its
  size and contents, and creates the GitHub issue with a token only it holds. The module holds no token.
  Rate-limit it and accept only known module names.
- **Files**: logs and saved games may hold players' names and chat, so they go to a private store, not
  into the public issue; a scheduled job links each issue to its files for the maintainers.
- **Costs**: a server to run and watch, a secret to keep, custom code to maintain under the basic rules'
  terms, and a privacy page in the module saying what is sent, where, and for how long.
- Only worth it when a module has many players who won't make accounts. Otherwise use A3 and A4.

## A6. What the AI may do on GitHub
Without asking: read issues, pull requests and workflow runs; open branches and pull requests; run the
checks. With the person's OK, once per kind of action: create labels and issues, comment, merge, tag a
release. Never: post on the forum or elsewhere outside the repository, change secrets or repository
settings, or upload to the Game Library.
