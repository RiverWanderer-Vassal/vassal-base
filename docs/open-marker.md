# Which module is open (`vbase.open`)

Mark, 2026-12-21: "vassal is not open for those modules. Can't you do something so that you know that!!"
A delivery must never replace a .vmod that Vassal has open, and must not ask to close one that isn't.

## What tells you
Tested on Vassal 3.8.4: a loaded module holds **no file handle** on its .vmod, so `lsof` on the file finds nothing.
Two things do tell:

1. **The Player's command line** names the exact .vmod it loaded (`... VASSAL.launch.Player ... /path/Game.vmod`),
   also after the Dock-name restart. `ps -axww -o args=` reads it with no permission. Only on the same computer.
2. **The open marker** (`OpenMarker`, started by `VassalFix.install`): while a delivered build is open, a hidden
   file `.<file>.vmod.open` beside the .vmod holds
   ```
   open on: <computer name>
   pid: <process>
   heartbeat: <milliseconds since 1970>
   ```
   rewritten every minute and removed when the module closes. A heartbeat 5 minutes old or older means closed
   (a crash or a sleeping computer). It works from anything that can read the folder, and from the other Mac when
   the folder is shared (iCloud). A delivered build is one with a version stub beside it (`<Name>-v<version>.txt`
   or `<Name>.txt`); a player's own copy gets no marker.

Window titles are not enough: reading another app's windows on a Mac needs Accessibility or Screen Recording
permission, and a loaded game or log puts its own file name first.

## Using it
`tools/deliver.sh` (vassal-module-core) checks both. A thread with only folder access reads the marker:
open if it exists and its heartbeat is under 5 minutes old; otherwise deliver.
