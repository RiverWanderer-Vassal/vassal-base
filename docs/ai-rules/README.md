# Guidance for building standard Vassal modules with AI

Guidance for building and maintaining a **standard Vassal module** (stock Vassal, maintainable by any
designer in the Vassal editor) with an AI assistant. Its governing principle: **every change an AI makes
can be examined and reverted by a human**, with nothing but the Vassal editor and the module's history.
It doesn't limit what the AI does; it keeps the result open to people. The module it produces needs no
AI, Java, git or Python to maintain; those only help. For module maintainers, not players. Rules version 3.1
(2026-12-20); each vassal-base release tag fixes a version, and `main` holds the current one.

## Use
Copy this folder's contents into the top of the module's repository, beside `module/` (the unpacked
module):

| File | What it is |
| --- | --- |
| `AGENTS.md` | The short rules an AI reads every turn (use it as `CLAUDE.md` too) |
| `docs/vassal-ai-rules.md` | The full rules, basic level: the canonical text |
| `docs/vassal-ai-github-advanced.md` | Advanced level: GitHub doing routine work (optional) |
| `tools/check_module.py` | File checks for a `.vmod` or unpacked module (Python 3.8+, no packages) |
| `tools/vsav.py` | Turns a saved game or setup (`.vsav`) into text and back, so an edit to it is a readable diff |
| `.github/ISSUE_TEMPLATE/` | The issue form behind Help > Report an issue |
| `.github/workflows/` | The advanced level's workflows (optional) |

Then start `module/AI/AI-NOTES.md` as the full rules' section 2 says, with `Rules version: 3.1`.

In a plain AI chat with no files, paste `docs/vassal-ai-rules.md`.

Worked example: https://github.com/riverwanderer/vassal-ai-rules-test, a small original module with these
files in place. There (December 2026) a good pull request passed the checks, a bad one failed for its planted
faults, a test release built a clean `.vmod`, an issue was labelled, report collection listed new forum
posts, and a pre-defined setup was edited as text and then loaded in Vassal 3.8.4 with the change in place.

Licence: LGPL 2.1, as the rest of this repository.
