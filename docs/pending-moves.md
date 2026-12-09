# Pending moves: the badge helper

A small program of its own, outside Vassal, that shows how many games wait on the player: a mark in the Mac menu bar
(the system tray on Windows and Linux), a list of the games, each one opening when clicked, and a notice when a
new one arrives. It stays after every module has closed and starts again at login.

The mark is the Vassal Plus icon (art/vassal-plus): faded when nothing waits, bright with the count in white on a
red pill on its right when games wait, at the smallest size where the number still reads (9 point bold); two digits
and "99+" widen it ([preview](pending-moves-icon.png)). The tooltip and the menu say the same in words.

There is no separate download: it ships inside any module that supports it. The first such module the player opens
installs it; a module carrying a newer helper updates it (the running helper restarts itself).

## Where things are
| What | Mac | Windows | Linux |
|---|---|---|---|
| pending folder (`Pending.folder()`) | `~/Library/Application Support/Vassal Modules/pending` | `%APPDATA%\Vassal Modules\pending` | `~/.local/share/Vassal Modules/pending` |
| helper jar (`Install.dir()`) | `.../Vassal Modules/pending-helper/vassal-pending-helper.jar` | same under `%APPDATA%` | same under `~/.local/share` |
| start at login | `~/Library/LaunchAgents/vbase.pending-helper.plist` | `HKCU\...\Run`, "Vassal pending moves" | `~/.config/autostart/vassal-pending-helper.desktop` |

The helper runs on the Java the module ran on (Vassal's own), menu bar only on a Mac (no Dock icon). It writes
`helper.log` in the pending folder.

## What a module does (`vbase.pending`)
Each module is a *source* with one file, `sources/<source>.json`, which it writes whole (through a rename, so the
helper never reads half of one). The package needs no Vassal classes.

```java
Install.ensure(true);                                  // as the module loads, if the player has the badge on
Pending.report("ccn", "CCN", waitingGames);           // whenever it learns which games wait (empty list: none)
Pending.server("ccn", "CCN", "https://.../waiting", 300, Map.of("Authorization", "Bearer ..."));
Pending.watch("his", "Here I Stand", "Here I Stand", Path.of(".../HIS PBEM"), "*.vlog", lastSeen);
Pending.remove("ccn");                                 // the player turned the badge off for this module
```

- `report`: the games the module knows wait now. Each `Entry` has an id, game, title, opponent, since (epoch ms)
  and `open` (a save, log or module file, or a URL).
- `server`: a game server the helper asks itself, no more often than `every` seconds (60 at least), while the
  module is closed. It must answer `{"waiting": [entries]}` (same fields as above) over https. Of the module's
  report and the server's last answer, the newer counts.
- `watch`: a folder where opponents' move files arrive (play by email saved to a folder, or a shared iCloud or
  Dropbox folder). Each file that matches the glob and changed after `seen` is a game waiting; the module moves
  `seen` on when the player has dealt with them (e.g. as it closes).

A server's headers may carry a player token. The source files are the player's alone: owner read and write only
where the system has POSIX permissions (Mac, Linux); on Windows they sit in the user's own AppData. The token is
kept as written there, not in a keychain: give the helper a token that can only read the player's waiting games.

The helper runs on `java.home`'s Java, never the process's command (with the Dock-name fix that is a link named
after a module). Vassal's Java lives inside a versioned install, so every `Install.ensure` rewrites the start at
login when that path has changed.

By hand, from any copy of the package: `java -cp vassal-pending-helper.jar vbase.pending.Install status|install|uninstall`.

## Still to do in the cores
- **Opt-in.** Installing puts a login item on the player's computer, so it needs their clear yes: a preference
  (Preferences, General), **off by default**, or a question asked once. Only when it is on does the module call
  `Install.ensure(true)` at load; turning it off calls `Install.uninstall()` (and `Pending.remove` for the module's
  source). Whether Mark's own modules default it on is his call.
- Each family's sources: the C&C UE server rooms (`server` or `report`) and a watched folder for play by email.
- Module tests set `vbase.test=true`: `Install` then writes files only (no registry, launchctl or start), and
  `vbase.pending.appData` / `vbase.pending.home` keep them out of the player's own folders.
