# Sealed, then revealed (`vbase.sealed`)

For a choice the rules make in secret and at the same time: both players assign air units, bid, or pick orders,
then all are shown. On one computer the players look away; between computers, Vassal would show each move as it is
made. `Sealed` lets each side commit to its choice first and show it only once every side has.

## How it works
- `Sealed.seal(what, side, text)` returns a command carrying a salted SHA-256 **commitment** to the choice and the
  choice **locked** (AES-GCM) with a key from this player's identity on this computer (`vbase.room.Identity`). The other
  computers learn only that the side has sealed. The choice rides in the game itself, so a save, a log, a turn-based room
  or a restart keeps it, and only the sealing player's computer can read it.
- When every side has sealed (`Sealed.allSealed(what, sides...)`), each side's computer sends `Sealed.open(what, side)`:
  the choice and its salt. Every computer checks them against the commitment and calls the module's
  `Host.opened(what, side, text, ok)`; a mismatch is reported in the chat log (⚠), never blocked.
- On by default in a game between people on different computers or in a turn-based room (option "Seal secret choices"
  in the game's preferences). In a solo, hot-seat or bot game, or with the option off, `seal` opens the choice at once.
- Opening is a reveal for Undo: it is never taken back. A sealed choice can be undone until it is opened.

## How a module uses it
```java
Sealed.start(new Sealed.Host() {
  public void sealed(String what, String side) { /* show "NATO has assigned its air units" */ }
  public void opened(String what, String side, String text, boolean ok) { /* place the units the text names */ }
});
Command c = Sealed.seal("Turn 3: strategic air", mySide, encodeAssignments());
c.execute(); send(c);
// whenever a seal arrives or is made here: when every side has sealed, open your own
Command o = Sealed.open("Turn 3: strategic air", mySide); if (o != null) { o.execute(); send(o); }
```
- Keep the pieces off the map (or masked) until the choice is opened: the moves themselves would show it.
- `what` is public text naming the choice and the turn; `text` is any string the module can read back.
- Never a player's name or Vassal password in either.

## Tests
`SealedTest` (offline: commitments, locking, the commands' text); vassal-module-core's `CheckSealed` (in Vassal:
seal, state saved and restored, open, checked).
