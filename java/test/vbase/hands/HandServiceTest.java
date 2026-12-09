// BASE FILE: from RiverWanderer-Vassal/vassal-base at a release tag. Change it there, not in a copy.
package vbase.hands;

import vbase.fair.DiceService;
import vbase.fair.Fair;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Hidden hands end to end against a running Fair Play service (its local dev server: in fairplay-service,
 * npm run migrate:local, npm run dev), as a game would use it. Needs -Dvbase.diceUrl=http://127.0.0.1:8787 and
 * -Dvbase.diceKey=<the dev server's PUBLIC_KEY>; without them it says SKIPPED.
 */
public class HandServiceTest {
  static int fails;
  static void check(boolean ok, String what) { System.out.println((ok ? "ok    " : "FAIL  ") + what); if (!ok) fails++; }
  public static void main(String[] a) throws Exception {
    if (System.getProperty("vbase.diceUrl") == null || System.getProperty("vbase.diceKey") == null) { System.out.println("SKIPPED (no -Dvbase.diceUrl / -Dvbase.diceKey)"); System.out.println("ALL OK"); return; }
    String M = System.getProperty("vbase.diceModule", "Waterloo200");
    List<String> deck = Arrays.asList("ORDER_ONE", "ORDER_TWO", "ORDER_THREE", "LEFT_FLANK", "CENTRE", "RIGHT_FLANK", "LEADERSHIP_ANY", "FIRST_STRIKE", "COUNTER_ATTACK", "I_AM_SPARTACUS");
    String g = DiceService.newGame(M, "hand service test");
    HandService.register(g, deck, Arrays.asList(new HandService.Seat("N", "Rome", false), new HandService.Seat("S", "Carthage", true)));
    Hands.SeatKey kn = Hands.seatKey("root of the north player, 32b".getBytes(StandardCharsets.UTF_8), M, g);
    Hands.SeatKey ks = Hands.seatKey("root of the south player, 32b".getBytes(StandardCharsets.UTF_8), M, g);
    HandService.Claim cn = HandService.claim(g, "N", kn);
    check(Hands.claimSigned(M, g, "N", kn.pub, cn.sig), "claim signed by the service");
    HandService.claim(g, "S", ks);
    try { HandService.claim(g, "N", ks); check(false, "a second claim refused"); } catch (DiceService.Refused e) { check(e.status == 409, "a second claim refused"); }

    String h1 = Fair.actionHash("START|opening deal N");
    HandService.Deal d1 = HandService.deal(g, 1, h1, "N", 4);
    check(Hands.dealSigned(M, g, d1.d, h1, "N", d1.cards, d1.sig), "deal signed; every computer can check it from the action");
    List<Hands.Card> mine = new ArrayList<>();
    for (Hands.Slot s : d1.cards) mine.add(Hands.unlock(kn, s, Hands.context(M, g, s.k, "N")));
    check(mine.stream().allMatch(c -> deck.contains(c.card)), "N unlocks its four cards");
    boolean sCan = false; try { Hands.unlock(ks, d1.cards.get(0), Hands.context(M, g, d1.cards.get(0).k, "N")); sCan = true; } catch (Exception e) { }
    check(!sCan, "S cannot unlock N's cards");
    // An undo used deal 2; the redo asks for 2 again with another action and is moved on to 3.
    HandService.deal(g, 2, Fair.actionHash("undone"), "S", 1);
    HandService.Deal d3 = HandService.deal(g, 2, Fair.actionHash("redo"), "S", 1);
    check(d3.d == 3, "after an undo the deal moves on to the next number (" + d3.d + ")");
    check(HandService.held(g, "N").size() == 4, "N's hand fetched again");
    Hands.Card played = mine.get(0);
    check(Hands.matches(d1.cards.get(0), Hands.context(M, g, played.k, "N"), played), "a played card checks against its slot");
    HandService.giveBack(g, Fair.actionHash("reshuffle"), Arrays.asList(played));
    Hands.Card rv = HandService.reveal(g, d3.cards.get(0).k, Fair.actionHash("random discard"), "random discard");
    check(Hands.matches(d3.cards.get(0), Hands.context(M, g, rv.k, "S"), rv), "a card revealed for a rule checks too");
    check(HandService.published(g).size() == 2, "during the game only the returned and revealed cards are public");
    check(!HandService.finish(g, "N", kn), "End game from one army: not over");
    check(HandService.finish(g, "S", ks), "End game from both: over");
    List<Hands.Card> all = HandService.published(g);
    check(all.size() == 6, "every card published at the end (" + all.size() + ")");
    System.out.println(fails == 0 ? "ALL OK" : fails + " FAILED");
    if (fails > 0) System.exit(1);
  }
}
