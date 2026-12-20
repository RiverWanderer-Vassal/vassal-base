# AI rules for building standard Vassal modules

Rules for building and maintaining a **standard Vassal module** (stock Vassal, maintainable by any designer
in the Vassal editor) with an AI assistant. For module maintainers, not players. Rules version 3.0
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
| `.github/ISSUE_TEMPLATE/` | The issue form behind Help > Report an issue |
| `.github/workflows/` | The advanced level's workflows (optional) |

Then start `module/AI/AI-NOTES.md` as the full rules' section 2 says, with `Rules version: 3.0`.

In a plain AI chat with no files, paste `docs/vassal-ai-rules.md`.

The workflows and the checker were run on a small test module on GitHub (December 2026): a good pull
request passed, a bad one failed for its planted faults, a test release built a clean `.vmod`, an issue
was labelled, and report collection listed new forum posts.

Licence: LGPL 2.1, as the rest of this repository.
