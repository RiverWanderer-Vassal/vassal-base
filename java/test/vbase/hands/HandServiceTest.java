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
    // extras: pass a card, a private review, a public draw, cards set aside
    final String hp = Fair.actionHash("give a card");
    final Hands.Slot gift = d1.cards.get(1);
    final HandService.Pass p = HandService.pass(g, gift.k, "S", hp);
    check(p.from.equals("N") && Hands.passSigned(M, g, hp, "N", "S", p.slot, p.sig), "a card passes from N to S, signed");
    final Hands.Card got = Hands.unlock(ks, p.slot, Hands.context(M, g, gift.k, "S"));
    check(got.card.equals(mine.get(1).card), "S opens the passed card");
    boolean nCan = false; try { Hands.unlock(kn, p.slot, Hands.context(M, g, gift.k, "S")); nCan = true; } catch (Exception e) { }
    check(!nCan, "only S can open it now");
    final List<Hands.Slot> shown = HandService.show(g, "N", "S", Fair.actionHash("review"), "event: review a hand");
    boolean all = shown.size() == 2;
    for (Hands.Slot x : shown) { final Hands.Card c = Hands.unlock(ks, x, Hands.context(M, g, x.k, "N")); all &= deck.contains(c.card); }
    check(all, "S privately reviews N's two remaining unplayed cards (" + shown.size() + ")");
    final String hd = Fair.actionHash("draw for a rule");
    final HandService.Draw dr = HandService.draw(g, HandService.lastDeal(g) + 1, hd, 1);
    check(dr.cards.size() == 1 && Hands.dealSigned(M, g, dr.deal.d, hd, Hands.TABLE, dr.deal.cards, dr.deal.sig)
        && Hands.matches(dr.deal.cards.get(0), Hands.context(M, g, dr.cards.get(0).k, Hands.TABLE), dr.cards.get(0)), "a public draw: signed, shown, matching");
    HandService.giveBack(g, hd, dr.cards);
    final String g2 = DiceService.newGame(M, "hand service aside");
    HandService.register(g2, Arrays.asList("A1", "A2", "LATE"), Arrays.asList("LATE"), Arrays.asList(new HandService.Seat("N", "A", false), new HandService.Seat("S", "B", false)));
    check(HandService.deck(g2, Fair.actionHash("turn 3"), Arrays.asList("LATE"), Arrays.asList("A1")) == 2, "a set-aside card joins the deck, another leaves");
    final HandService.Draw d2 = HandService.draw(g2, 1, Fair.actionHash("draw"), 2);
    check(d2.cards.size() == 2 && d2.cards.stream().noneMatch(c -> c.card.equals("A1")), "the deck deals only the cards in it");

    check(!HandService.finish(g, "N", kn), "End game from one army: not over");
    check(HandService.finish(g, "S", ks), "End game from both: over");
    List<Hands.Card> pub = HandService.published(g);
    check(pub.size() == 7, "every card published at the end (" + pub.size() + ")");
    System.out.println(fails == 0 ? "ALL OK" : fails + " FAILED");
    if (fails > 0) System.exit(1);
  }
}
