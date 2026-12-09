# Hidden hands (`vbase.hands`)

For games with cards that only their holder may see, played between people on different computers. Without it,
every computer holds every hand: a save, a log or Vassal's own Synchronize carries them in plain text. With it, the
Fair Play service is the dealer, as in the C&C UE modules (cc-ue-core docs/fair-play.md, "Hidden hands", format
`cchand1`; `Hands` and `HandService` are cc-ue-core's with the package changed).

## How it works
- The service keeps the deck. Each card it deals is locked (X25519 + AES-GCM) to the key of the seat that holds it, with
  a salted fingerprint that every computer records. The deal is numbered and signed, and bound to the action's hash,
  as a roll is.
- Playing a card reveals it (card and salt); every computer checks it against the fingerprint, so nobody can play a
  card they were not dealt. Hand sizes stay public.
- When the game is over (seats of two sides press End game, or 30 days without activity) the service publishes every
  card, so replays, films and reports show everything.

## How a module uses it
The module's rules code holds the hands; Vassal pieces only show what this computer may see.
- **Set up:** after `DiceService.newGame` (or with the turn-based room's game), `HandService.register(game, deck, seats)`:
  the card names (public) and each seat with its side (`army`; seats of one side approve each other's new keys and
  vote End game together), `bot` for a seat a bot plays on a player's computer.
- **Claim:** each seat's computer calls `HandService.claim(game, seat, hands.key())` with `hands = new HiddenHands(module, game)`.
  The key comes from the player's identity on this computer (`vbase.room.Identity`), never from Vassal's getUserId().
  The first claim wins; tell a refused player "Another computer has already claimed this hand."
- **Draw:** `HandService.deal(game, d, actionHash, seat, count)` off the UI thread, numbered 1, 2, 3 per game. Put the
  deal number, `Hands.wire(slots)` and the signature in the command, never the card. Every computer checks
  `hands.dealOk(...)` and adds the unknown cards to that seat's hand; the owner opens them with `hands.open(seat, slots)`
  and keeps them in memory only (open them again from the save, or `HandService.held` on another computer).
- **Play:** put `Hands.wire(card)` in the command; every computer checks `hands.playOk(slot, seat, card)` and reports a
  failed check in the chat log (⚠).
- **A rule that needs a card nobody played** (a random discard): pick the slot on public information, then
  `HandService.reveal`. **A reshuffle** returns played or revealed cards with `HandService.giveBack`.
- **End:** `HandService.finish(game, seat, key)`; once over, `HandService.published(game)` fills in every slot.
- Solo, hot-seat and bot-only games keep their cards locally: there is nobody to hide them from.

## Tests
`HandsTest` (offline: cards the real service locked open in Java, fingerprints, wire text, keys from the identity) and
`HandServiceTest` (end to end; skipped without `-Dvbase.diceUrl` and `-Dvbase.diceKey`).
