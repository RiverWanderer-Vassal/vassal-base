# Fair Play dice

`vbase.fair`: secure dice for any module, from the Fair Play service (the C&C UE modules' service and signatures, so
one service and one audit record serve every module).

## What players see
- In a game between people on different computers (online on Vassal's server, or by email), every roll the module
  makes comes from the Fair Play service. The log line says "Fair Play roll 12".
- Every other computer checks each roll as it arrives, or when the log is stepped through: the service's signature,
  that the dice are the ones the seed gives, that the roll is the one described, and that the numbers follow on. A roll
  that fails, or one made without the service, stands as played; a warning (⚠) in the chat log says which roll and
  why. Nothing is ever refused or blocked, and there are no popups.
- Without the network (or with the service at its daily limit, or the option off) the roll is made on the roller's
  computer, and every computer logs that it was not secured and why.
- Solo, hot-seat and bot games roll on the computer as before: nothing to secure.
- Preference: "Fair Play dice in games against other players", on by default.
- The game's record on the service (`FairPlay.auditUrl()`) lists every roll asked for, refusals included, so asking
  again for a better roll shows up there and as a "rolls N to M were asked for and not played" warning.

## How it works
- The service: `POST /games {module, label}` gives the game's id (the first secured roll asks for it; it then travels
  with the rolls and is saved with the game). `POST /games/{id}/rolls {n, actionHash}` gives a seed, signed
  (Ed25519) over `ccdice1|module|game|n|actionHash|seed`. Numbers run 1, 2, 3 ... per game; each is bound to one roll.
- The roll's hash is SHA-256 of `description|countdsides` (`RollCommand.core`). The description is the module's
  public text for the roll ("Combat at the farm, turn 3: 4 blocks"); a different description is a different roll.
- The dice are drawn from the seed by `Draws` (SHA-256 counter mode, no bias), as in the C&C UE modules: never change it.
- The service's public key is built in (`Fair.LIVE_KEY`); `-Dvbase.diceKey` adds a test key, `-Dvbase.diceUrl` points
  at a local copy of the service.
- A secured roll is a reveal for Undo (`vbase.undo`): it is never taken back.
- The module's label must be in the service's `MODULES` (fairplay-service `wrangler.jsonc`); adding one is a deploy.

## Rules
- Never send a player's name or Vassal password (`getUserId()`): the label names the scenario only, and computers are
  told apart by a random id made for each session.
- Players see "Fair Play", never the service's address.
- The service needs Java 15 or later to check signatures (Vassal 3.8 ships Java 21); on an older Java every roll is
  made locally and reported as such.

## Using it
```java
FairPlay.start(() -> "ExampleGame");            // once, from addTo (a Host: serviceModule, label, secure, texts)
FairPlay.Roll r = FairPlay.roll("Combat at the farm, turn 3: 4 blocks", 4, 6);
step = step.append(r.command);                  // send it with the step, before the step's own commands
log("... " + Arrays.toString(r.faces) + " (" + r.note + ")");
```
`Host.secure()` decides whether a game's rolls need securing (default: two or more people hold sides, by their Vassal
ids compared on this computer). `Roll.more()` gives further numbers from the same seed (to pick at random); only the
dice are checked by the other computers.

On the event thread a roll waits for the service (a few seconds at most) with the wait cursor; anything slower falls
back to a local roll, reported.

## Tests
`vbase.fair.FairTest` (the dice and hashes against the C&C UE values, signatures with a throwaway key, every check, the
command as it travels). `vbase.fair.ServiceTest` runs against a local service (`npm run dev` in fairplay-service with a
test key in `.dev.vars`; `-Dvbase.diceUrl=http://127.0.0.1:8787 -Dvbase.diceKey=<its public key>`), skipped otherwise.

## Discord sign-in and bans (v0.14.0)
A new game carries the player's secret (the one /players/* take), so the service knows who started it. For the
modules the service lists in REQUIRE_SIGNIN (Waterloo200, Fleet, HereIStand; the C&C UE modules stay open) a game
without a signed-in player is refused with 401: the roll is made here, logged as not secured, and the player is
offered Tools > Sign in with Discord… (once a session). A banned account (Mark bans players from his Discord server;
the service copies the list) gets 403 on new games, claims, rolls, deals and moves in games it started: the chat says
so plainly and the rolls are made here, not secured. Nothing is ever a dead end.
