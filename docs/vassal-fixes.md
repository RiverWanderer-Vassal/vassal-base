# Vassal fixes

Where Vassal itself falls short of a standard and Mark has proposed the fix to Vassal, vassal-base carries the same
behaviour as module code until a Vassal release has it. Each fix lives in `java/src/vbase/vassalfix/`, isolated
and marked `VASSAL FIX, TO BE REMOVED`, with the Vassal pull request it stands in for; nothing else uses it.
- **About and the Mac Dock icon** (Mark, 2026-12-08: "include this custom fix to vassal About... standards and mac
  desktop icons in our vassal module design as an isolated custom code fix- to be removed if vassal ever implements
  it in core"). From Mark's Vassal PRs [15381](https://github.com/vassalengine/vassal/pull/15381) (About screen
  rationalisation) and [15385](https://github.com/vassalengine/vassal/pull/15385) (the module's icon in the Dock):
  - **One About for the module, where the system puts it:** on a Mac the application menu's About opens the
    module's About (not Vassal's); on Windows and Linux "About <module>" is the last item of Help. The About
    Screen's own Help item is hidden, so there is never a second About for the module; the module's About shows
    Vassal's version, so the Player needs no About Vassal of its own.
  - **The About box follows the system:** the module's About picture (scaled down only if over 640 x 480, for the
    box alone) above its name in bold and the lines: version, Additional module info, extensions. Mac: a panel with
    no title or buttons, closed by its close button, Esc or Cmd-W. Windows: modal, OK. Linux: modeless, Close.
    Choosing About again brings an open one to the front.
  - **Vassal's badge at the bottom right of every About window** (Mark, 2026-12-08: "the about standard should
    include a small Vassal icon and the small text Vassal Engine (version) in the bottom right of the about
    window"): Vassal's logo at 16 px and "Vassal Engine 3.8.4" in small text; a click opens that release's page on
    GitHub. A game with its own About page adds `VassalFix.vassalBadge(colour)` at its bottom right. This one is
    Mark's own standard, not in his Vassal PRs.
  - **The module's own icon in the Mac Dock:** its About picture on a rounded tile (Apple's grid) with Vassal's
    badge. A nearly square picture fills the tile; any other is shown whole on its own, with clear space round it, so a
    box cover's title is never cut. A module with no About picture, or only a copy of Vassal's splash, gets a tile
    of game pieces in a colour of its own (the same every time).
  - **The module's icon on Windows and Linux** (Mark, 2026-12-18: "make the vassal icons (Mac Doc) and Vassal+ tools
    cross-platform"): those systems take the taskbar's, the dock's, Alt-Tab's and the title bar's icon from each
    window, not from a Dock call, so the same tile is set on the Player window and on every window the module opens
    after it, at 16 to 256 px (the sizes Windows and Linux ask for at 100% to 200% scaling), cropped to the tile's edge
    (no Apple grid margin) and with Vassal's badge from 32 px up (below that it is a smudge). Each module has its own
    Player, so every window there is the module's.
  - **What stays Mac only, and why:** the module's name in the Dock (below). On Windows the taskbar already shows the
    window's title, which is the module's name; all Vassal windows share one taskbar group there, which only native
    code could change. On Linux a dock groups windows by Java's class name ("VASSAL-launch-Player" for every module);
    stock Java gives a module no way to change it, so every module shares one dock entry (each window shows the
    module's own icon). On both, an extension's or save's file icon is the Vassal installer's.
  - **The module's name, not "java", in the Mac Dock** (Mark, 2026-12-08: "self-launching modules might be the answer
    here, as it seems that the Vassal Module Manager - as it stands - is what is obstructing resolution"). The Dock
    labels a Player by its program file, java, whatever `-Xdock:name` says (checked on Mark's iMac). So the Player
    restarts itself once, as the module loads, through a link named after the module
    (`~/Library/Application Support/Vassal Modules/dock/<name>/<name>`, to the same java, same arguments, plus
    `-Dvbase.dockNamed=1`), and halts once the copy is up (`DockName`, from cc-ue-core's). Costs a few seconds at
    opening, and the Module Manager no longer knows the module is open. Skipped off a Mac, headless, on Mark's own
    Vassal build (it names the Dock itself), when turned off in Preferences > Compatibility ("Show the module's name in the
    Mac Dock"), and after a failed copy (a `failed` file beside the link, with `console.log`). Every step logs a
    "Vassal fix:" line to Vassal's errorLog.
- **How a module uses it:** keep Vassal's About Screen in the buildFile, so the module still has an About without
  the custom code, and call it **first** in the module's `addTo`:
  `if (vbase.vassalfix.VassalFix.install(null)) return;` (the standard About box), or `install(MyAbout::open)`
  for a module that draws its own About page (it still gets the placement and the Dock). When it returns true the
  Player is about to halt for the Dock name's restart, so nothing else may be set up (no logs, no reports). The
  component that calls it must come after the About Screen in the buildFile, or the About Screen's own Help item
  is not hidden. `java/test/vbase/vassalfix/VassalFixTest.java` checks what needs no module; each core's own
  module test checks the menus and the About box (vassal-module-core `test/CheckVassalFix.java`).
- **To remove** (when Vassal has both PRs and the modules' oldest supported Vassal is at least that release):
  delete `java/src/vbase/vassalfix/` and its test here, release, and in each core remove its module check and the
  `VassalFix.install` line from each module's `addTo`. Check the PRs whenever the current Vassal is raised in
  `tools/vassal-lib.sh`.
