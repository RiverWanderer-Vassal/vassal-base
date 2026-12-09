# Undo and Redo

The standard of the C&C Ultimate Edition modules (cc-ue-core, Mark 13 Nov to 3 Dec 2026), made universal for every
Vassal module Mark maintains (Mark, 9 Dec 2026: "undo and redo follow the core rules established by ccue, including
buttons ... those should apply universally with my vassal modules").

## The rules
- **Undo** goes back one step at a time, as far as you like, over **your own** steps, until a step that showed hidden
  information to the other side: it rolled dice, drew cards, revealed a hidden piece or a face-down card, or it
  answered the opponent's decision (their reply is a reveal). The limit is the step after it. It is worked out from
  the game as it now stands: if the opponent undoes back to your step, you may undo on.
- **Solo and hot-seat:** no limit. **Against a bot:** the same limit as against a person. An **observer** never undoes.
- **An undo is never logged** ("UNDO:" lines are not written): the log shows the game as finally played.
- **Redo** puts back the next undone step exactly as it was played, within the current game (not kept in a save);
  any new step clears it.
- **Vassal's own Undo** (its toolbar button and key) uses this Undo, under the same limit.
- **Back and Reset** (where a module has phases): Back takes back your last step (this Undo); Reset takes back every
  step of the current phase, or of the previous phase when nothing has been done in this one yet, never past the limit
  above. Hovers: Back "Take back your last step."; Reset "Take back every step of this phase: it starts again.",
  "Nothing done in this phase yet: take back the previous phase's steps, as far as allowed, so it starts again.",
  "Nothing to take back yet."

## The buttons and keys
- Two buttons side by side, the same size, each a drawn turning arrow, one the mirror of the other (`UndoRedo.pair()`).
- Their hover says what each would do now ("Takes back your last step: ...", "Puts back the step you undid ...") or
  why not, with the rule underneath (`UndoRedo.refresh`).
- Greyed buttons stay readable: a solid stone-grey face (#d6d3c9) with dark grey text (#4a4944), never the platform's
  see-through disabled look (`vbase.ui.ReadableButton`; every button a module makes should be one).
- Keys, from any of the module's windows (not over a modal dialog, not while typing in a non-empty text field):
  **Ctrl+Z** (Cmd+Z on a Mac) and **Page Up** undo; **Ctrl+Y** (Windows/Linux) or **Ctrl+Shift+Z** (Cmd+Shift+Z) and
  **Page Down** (only when there is something to redo; otherwise Page Down stays Vassal's) redo; **F8** a comment on
  the last action where the module has one (`UndoRedo.keys`).

## The code (`vbase.undo`)
| Class | What |
|---|---|
| `Undo` | The rules: `limit`, `refusal` (a text key saying why not), `canUndo`, and `Redo` for a module keeping its own record. No Vassal classes. |
| `UndoRedo` | The two buttons, their hovers and the keys; the module supplies a `Host` (can undo, why not, undo, can redo, how many, redo). |
| `Texts` | The words, English built in (from the C&C UE modules); `Texts.or(moduleLookup)` puts a module's translations first. |
| `VassalSteps` | A ready `Host` for a module whose steps are Vassal commands: `record(command, label, side, revealed)` after each step; undo sends the step's own undo without its chat lines; redo re-sends the step; `claimVassalUndo()` makes Vassal's own Undo button use it and blocks Vassal's own undo stack. |

A module with its own rules engine and record (C&C UE) uses `Undo` and `UndoRedo` with its own `Host`; a module on
Vassal's commands uses `VassalSteps`. Either way the module decides, for each step, whose it was and whether it
showed hidden information: that is game knowledge, never the base's.
