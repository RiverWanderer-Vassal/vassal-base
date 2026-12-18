# Pending moves: the badge helper

A small program of its own, outside Vassal, that shows how many games wait on the player: a mark in the Mac menu bar
(the system tray on Windows and Linux), a list of the games, each one opening when clicked, and a notice when a
new one arrives. It stays after every module has closed and starts again at login.

The mark is the Vassal Plus icon (art/vassal-plus): faded when nothing waits, bright with the count in white on a
red pill on its right when games wait, at the smallest size where the number still reads (9 point bold); two digits
and "99+" widen it ([preview](pending-moves-icon.png)). The tooltip and the menu say the same in words.

On Windows and Linux the tray is square and small (16 to 24 points), so the mark is drawn square at the tray's own
size (`SystemTray.getTrayIconSize`, with 1.25x, 1.5x and 2x copies for scaled screens): the icon fills it and the
pill sits over its top right, with one digit or "9+" (Mark, 18 Dec 2026: cross-platform). The tooltip and menu
give the exact count. On Windows the menu opens with a right click, as AWT tray icons do.

The menu also starts Vassal: "Open Vassal x.y.z" is the newest published release installed, "Open another Vassal"
lists other releases, and "Open a Vassal dev build" lists builds from source (a `-SNAPSHOT` library named in
Vengine.jar, or a version with more than numbers). A copy whose Module Manager is running is greyed out. The Vassal
update notice compares the newest release on GitHub with the newest release installed, never with a dev build.

There is no separate download: it ships inside any module that supports it. The first such module the player opens
installs it; a module carrying a newer helper updates it (the running helper restarts itself).

## Where things are
| What | Mac | Windows | Linux |
|---|---|---|---|
| pending folder (`Pending.folder()`) | `~/Library/Application Support/Vassal Modules/pending` | `%APPDATA%\Vassal Modules\pending` | `~/.local/share/Vassal Modules/pending` |
| helper jar (`Install.dir()`) | `.../Vassal Modules/pending-helper/vassal-pending-helper.jar` | same under `%APPDATA%` | same under `~/.local/share` |
| start at login | `~/Library/LaunchAgents/vbase.pending-helper.plist` | `HKCU\...\Run`, "Vassal pending moves" | `~/.config/autostart/vassal-pending-helper.desktop` |
| Vassal copies for "Open Vassal" | `/Applications`, `~/Applications`: `VASSAL*.app` | Program Files, Local AppData: `VASSAL-x.y.z\VASSAL.exe` | `~`, `/opt`: `VASSAL-x.y.z/VASSAL.sh`; `/usr/share/vassal` (.deb, .rpm); Flatpak `org.vassalengine.vassal` (system and user), started with `flatpak run` |
| "Bring to front" | yes | no (Windows does not let one program raise another's windows) | no (same, on most desktops) |

**Linux desktops with no tray** (plain GNOME, as on Fedora and Debian; Ubuntu's GNOME has one): the helper could
only quit, so `PendingBadge` neither asks nor installs there, and if the player turns the switch on it says why and
turns it back off. **Vassal's Flatpak:** inside the sandbox `XDG_DATA_HOME` and `XDG_CONFIG_HOME` are the sandbox's
own, so the pending folders and the autostart entry use the player's real `~/.local/share` and `~/.config` (the
Flatpak shares the home folder), and the start at login runs the helper through `flatpak run --command=java
org.vassalengine.vassal`. Started from a module in the Flatpak, the helper runs in that sandbox until the next login.

The helper runs on the Java the module ran on (Vassal's own), menu bar only on a Mac (no Dock icon). It writes
`helper.log` in the pending folder.

## What a module does (`vbase.pending`)
Each module is a *source* with one file, `sources/<source>.json`, which it writes whole (through a rename, so the
helper never reads half of one). The package needs no Vassal classes.

```java
Install.ensure(true);                                  // as the module loads, if the player has the badge on
Pending.report("ccn", "CCN", waitingGames);           // whenever it learns which games wait (empty list: none)
Pending.server("ccn", "CCN", "https://.../waiting", 300, Map.of("Authorization", "Bearer ..."));
Pending.refresh("ccn");                                // ask the server now (the module started, a move was made)
Pending.watch("his", "Here I Stand", "Here I Stand", Path.of(".../HIS PBEM"), "*.vlog", lastSeen);
Pending.remove("ccn");                                 // the player turned the badge off for this module
```

- `report`: the games the module knows wait now. Each `Entry` has an id, game, title, opponent, since (epoch ms)
  and `open` (a save, log or module file, or a URL).
- `server`: a game server the helper asks itself, no more often than `every` seconds (60 at least), while the
  module is closed. It must answer `{"waiting": [entries]}` (same fields as above) over https, and may add
  `"active": n`, the player's unfinished games there: at 0 with nothing waiting, the helper stops asking on the
  interval until the module writes its source file again (at most once a minute) or Refresh; so it does for a key the
  server refuses (401 or 403, which also empties its list). Of the module's report and the server's last
  answer, the newer counts.
- `refresh`: the helper asks the source's server at its next look (within 20 seconds), whatever the interval. The
  helper itself asks every server at once when it starts and from its **Refresh** menu item. `serverWorks` says
  whether the source has a server whose key was not refused (else give it a new one).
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

## Safety (Fable review, 9 Dec 2026)
- **What a click opens:** only Vassal saves and logs (`.vsav`, `.vlog`) that are regular local files (no links, no
  network share paths of any spelling; a mapped network drive still counts as local), and `https` pages. Never a module, a program or another kind of link, whatever a source file or a
  game server says.
- **Servers:** `https` to any host, plain `http` only to this computer (exact host). No redirects are followed, so
  headers never reach another address. Each answer has 20 seconds all told, at most 1 MB, nesting at most 64 deep.
- **Files:** a source file over 256 KB, or one that cannot be read, is that source's problem only; at most 50 games
  per source. The pending folders are the player's alone (owner only, where POSIX), written through private temporary
  files under a lock, so two Vassal windows never lose each other's changes.
- **Updates:** full releases only (never pre-releases or drafts); the page opened is built by the helper from the
  repository and the tag, never taken from GitHub's answer. GitHub is asked once a day (an hour after a failure) and
  sees the player's address and which release lists are read; the Settings item turns online checks off.
- **The helper jar** is named per version and never overwritten while running (Windows locks it); `current.txt` names
  the one to run. A module never replaces a helper of the same or a newer version. Any module (or anything else
  running as the player) can install its own helper: that is persistence as the player, not more rights.
- **Start at login** is the player's choice in the helper's Settings: once off, a module never turns it back on.
  It names the Java of the Vassal that installed it; after Vassal moves, the next module that calls
  `Install.ensure` writes the new path. Until then the helper does not start at login.
- A module's own watched folders still count files changed after its `seen` time (a file synced late with an old
  date can be missed there); the player's own watched folders count any file that was not there when added.
- System tools are run by full path (`/bin/launchctl`, `%SystemRoot%\System32\reg.exe`, `/usr/bin/id`).
- Not yet run on Windows or Linux desktops; Windows writes the Run value through `reg import`.

## In a module: the switch (`vbase.badge.PendingBadge`, v0.12.0)
Installing puts a login item on the player's computer, so it needs their clear yes (Mark, 10 Dec 2026: "ask the
player once"). One call from the module's addTo, `PendingBadge.start(() -> "waterloo200")` (the release key), adds a
preference on the General tab. The player is asked once for all their modules (Mark, 10 Dec 2026: "if the badge is
already installed, turn it on per module. If first time for any module prompt, otherwise take the last answer"): a
module new to this computer turns itself on when the helper is installed, else takes the player's last answer in any
module (`pending-badge-answer.txt` beside the helper's folder), and asks only when there is none. Changing the
preference in any module becomes the last answer. Only while it is on does the module call `Install.ensure(true)`,
`Pending.module(...)` (its version and full releases, for the update line) and `TurnBased.badge(...)`; turning it off
calls `Pending.remove` for the module's own source only: other modules may still use the helper. The player stops the
helper itself from its own Settings (Start at login) or Quit; `Install.uninstall()` is for a deliberate "remove the
helper" command.

## Still to do in the cores
- Each family's sources: the C&C UE server rooms (`server` or `report`) and a watched folder for play by email.
- Module tests set `vbase.test=true`: `Install` then writes files only (no registry, launchctl or start), and
  `vbase.pending.appData` / `vbase.pending.home` keep them out of the player's own folders.
