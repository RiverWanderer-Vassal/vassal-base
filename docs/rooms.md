# Turn-based play on the server

`vbase.room`: any module's games played turn by turn through the Fair Play service's game rooms, the same rooms the
C&C UE modules use (fairplay-service `src/rooms.js`): no files to swap, the moves live when both players are in, a
Discord note when it is your move, and a move timer.

## What players see
A **Turn-based** button on the toolbar, and in Vassal's **Tools** menu (below its dividing line, worded and placed as in
the C&C UE modules) **Turn-based games…** (the same choices) and **Sign in with Discord…**. The button has:
- **Start this game as turn-based…** (a game is open): choose your side and a move timer (none, 1, 3 or 7 days). The
  game goes to the server as it stands, and its code (32 letters and digits) is copied for you to send to the others.
- **Join a turn-based game…**: paste the code, choose a free side; the game opens as the starter left it, with every
  move since played in order.
- While in one: whose move it is (also on the button and in the Discord status), the code, Fetch the latest moves,
  Pass the move to… (for when the game can't tell whose move is next), Claim the game when the side to move ran out of
  time, and the game's Fair Play record.
- **Sign in with Discord…** (also in Tools): the "Discord notes" window, as in the C&C UE modules: sign in with Discord
  (in the browser), Unlink, Refresh; notes on or off for new games and for this game. Signed in, the player is pinged on
  the Vassal Integration Services Discord server when it is their move.
- Saving and opening a save or log of a turn-based game on the same computer picks the game up again from the server.
- **Anyone up for a game?…** (also in Tools): asks for an opponent on the Vassal Integration Services Discord server
  (below).
- Bot games are never turn-based: they stay on one computer.

## How it works
- **What travels is Vassal's own commands.** `LogTap` sees every command Vassal logs (Vassal has no listener for it,
  so its logger's list is wrapped once; a module's own Undo hook can listen there too): moves by the module's own
  code, Vassal's drags and menus, chat, Fair Play rolls. A short pause (1.5 seconds) after the last one, they are sent as one move. Every other computer executes and logs it,
  as if it had come over Vassal's server.
- **The start:** the game as it stood when it was started, encoded as Vassal sends it to a player who joins a live game
  (Synchronize), is the room's first actions; joining plays it in place of any open game. No save dialog either side.
- **Parts:** a room action holds at most 8,000 characters, so each payload is compressed and cut into parts
  (`Frames`: `vbr1|kind|part|parts|data`).
- **Turns:** the room accepts a move only from the side whose decision it is. After each move the module says whose
  decision comes next (`Host.awaiting()`). A change made out of turn (a chat line after passing the move) waits and goes
  with the player's next move.
- **Seats** are the sides, made safe for the room (letters, digits, `_`, `-`). A seat's token comes from this computer's
  identity (`Identity`: a random root secret in Vassal's configuration folder, owner-only), never from Vassal's
  password; the room keeps only its hash. The first claim on a seat wins.
- **Fair Play:** the room shares the game's Fair Play record (the same id), and a turn-based game's rolls are always
  secured.
- **Removal:** a room nobody joined goes after 7 days, any other 60 days after its last move (service settings).

## Using it
```java
FairPlay.start(fairHost);
TurnBased.start(new TurnBased.Host() {
  public String serviceModule() { return "ExampleGame"; }
  public String awaiting()      { return game.over() ? null : game.sideToMove(); }   // a roster side
});
```
Optional: `label()` (the scenario), `sides()`, `turn()`, `bot()`, `text(key, args)` for translations. The Discord
status shows "Turn-based · your move" when `DiscordStatus.Host.turnBased()` returns `TurnBased.status()`.

Pending-moves badge (`vbase.pending`, off by default): while the player has the badge on, the module calls
`TurnBased.badge("examplegame", "Example Game")` (and `TurnBased.badge(null, null)` plus `Pending.remove("examplegame")`
when they turn it off). Signed in with Discord, the module gives the helper one read-only key per computer
(`POST /players/waitkey`) for one shared source, `turnbased`: the helper asks `GET /players/waiting` for every module's
games at once, every five minutes while the player has unfinished games (the answer's `active`; at 0 it waits), at its
start and from its Refresh item; a module asks it to ask now (`Pending.refresh`) when it starts and after each move.
Not signed in, or on a service without the list, the module reports the game open here under its own source. Built
for the service's free plan: one request per player every five minutes at most, none while they have no games.

## Anyone up for a game?
`AskForGame` (Mark, 2026-12-22), in every module that starts `TurnBased`; ported from CCN UE's button. The player picks
a scenario, side, live or turn-based, and a note; the service posts it in one channel, naming the game first, so all
modules share the channel. If their game is open in a room of their own on Vassal's server, the post names the room.
- Signed in with Discord and on the Discord server; the window's third button is the missing step (sign in, join, or
  open the channel).
- One ask per player, five minutes apart; a new one replaces the old. It pings nobody.
- It comes down after two hours, with **Take my ask down**, or when this computer sees the game is full (as many players
  as `Host.sides()`, in the room or in the turn-based game).
- The channel, the hours, the modules that may ask and the off switch are in the service (`LFG` in its
  `wrangler.jsonc`; `src/ask.js`), so none needs a module release. A new module is added to that list. Its texts are the
  `ask.*` keys (`Host.text`).

## Not yet
Anticipated moves (answering ahead for the other side), the game list and invitations by player name (Discord
accounts), and moving a seat to another computer: the service has them (C&C UE uses them); the module side comes next.

## Tests
`vbase.room.RoomTest` (frames, JSON, seat ids, identity, texts). `vbase.room.RoomServiceTest` against a local service
(`-Dvbase.diceUrl=http://127.0.0.1:8787`): open, claims, the start in parts, a move, the turn check, live; skipped
otherwise.
