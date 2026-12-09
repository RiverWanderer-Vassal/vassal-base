# Discord status

`vbase.discord`: the player's Discord status ("Rich Presence") for any module, with the Discord app open on the same
computer. Ported from the C&C UE modules' standard (their transport is the same code), so every module shows the same.

## What players see
"Playing Vassal", then two lines and two pictures:
- **First line:** the game's name, or the game and its scenario (`Host.details()`; the game level shows the name only).
- **Second line:** Solo, Solo vs the bot, Online, Online · 3 players, Online vs Anna (only at "Everything"),
  Turn-based (vbase.room games), Setting up, Opening a game, Reviewing a log; at the turn level and above, then
  " · " and where the game stands (`Host.turn()`, e.g. "Turn 3") or "Game over".
- **Pictures:** the module's own (its key in the "Vassal" Discord application's Rich Presence art assets, 1024x1024)
  with the Vassal logo (`vassal`) as its badge. The application's owner uploads each module's picture there once.
- **Preference** (in the module's own tab): "Show on my Discord status", with Nothing, The game only, The game and
  the turn (default), Everything, including other players' names.

## Rules
- The Player only, never the Editor. Silent on any failure, and when Discord isn't running.
- Never `GameModule.getUserId()`: it is the player's Vassal password. Other players' names come from the server room.
- The window last brought to the front wins when several modules are open.
- `-DVASSAL.discord=false` turns it off; it never starts under test (`vbase.test`).
- One shared Discord application, "Vassal" (`DiscordStatus.APPLICATION_ID`, public); no secrets.

## Using it
```java
DiscordStatus.start(new DiscordStatus.Host() {
  public String name()  { return "Example Game"; }
  public String asset() { return "example"; }          // its picture in the Discord application
  public String turn()  { return "Turn " + turn; }      // optional: details, settingUp, bot, over, turnBased, text
});
DiscordStatus.changed();   // when the turn, phase or scenario changes (any thread)
```
Translations: `Host.text(key, args)` returns the game's words for the `discord.*` keys (null for English).

## Tests
`vbase.discord.StatusTest` (the lines from a Host) and `vbase.discord.DiscordTest` (the transport against a fake
Discord socket; the socket cases need Java 16 or later and are skipped before it).
