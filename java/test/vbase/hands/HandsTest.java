// BASE FILE: from RiverWanderer-Vassal/vassal-base at a release tag. Change it there, not in a copy.
package vbase.hands;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

/** Hidden hands, the module's side (Hands): keys, unlocking a card the real service locked, fingerprints, wire text. */
public class HandsTest {
  static int fails;
  static void check(boolean ok, String what) { System.out.println((ok ? "ok    " : "FAIL  ") + what); if (!ok) fails++; }

  // Made by fairplay-service 0.3.0 (wrangler dev, 22 Nov 2026) for seat N of game G, whose key came from ROOT.
  static final byte[] ROOT = "java-check-secret".getBytes(StandardCharsets.UTF_8);
  static final String G = "a0c37487a8402bbf8d0227ad9b8be7c6", PUB = "7hZR1dxDXmzJ9jX5vgBFWC+lE9dLG7Vt8vJySDNte0k=";
  static final Hands.Slot S1 = new Hands.Slot(1, "2fccc9c9069b9198f1ba9783994bbd58e4c4db7d236d501d1cc32cbc41a93c80",
      "cP7o1HqexKEQ1y15stOvW4iEvT79ZjN+ATk76or5BVgK9tEUg/GfdBr2DS4iqCpofqIboqXyG2EDbhug3nEMPZSxCBsfXDmM0a8R92zc8uk60J+Om8h8mkuUPohieTj7");
  static final Hands.Slot S2 = new Hands.Slot(2, "a6f13e539b21c9a838e6fffe07c7845ecaec5d3ec9e09c35a439bce53c30a1fd",
      "yOj/g4obKbNLwkuQL2JHB/2xLEyDPzbajyI2vlMk8Xgi0CjZeQ8Dm0D4qttpOizvzCc7/kn7pSug2lM9W7HvEmp8hMjKFMFJIjJy9GHa6RCuIT0Ttu/GMI8bMA==");

  public static void main(String[] a) throws Exception {
    Hands.SeatKey k = Hands.seatKey(ROOT, "CCAue", G);
    check(k.pub.equals(PUB), "seat key from the root matches the one the service locked to");
    check(Hands.seatKey(ROOT, "CCAue", G).token.equals(k.token) && k.tokenHash.equals(Hands.sha256(k.token)), "same root, same key and token");
    check(!Hands.seatKey(ROOT, "CCAue", "another").pub.equals(PUB), "another game, another key");

    Hands.Card c1 = Hands.unlock(k, S1, Hands.context("CCAue", G, 1, "N"));
    Hands.Card c2 = Hands.unlock(k, S2, Hands.context("CCAue", G, 2, "N"));
    check(c1.card.equals("ORDER_THREE") && c2.card.equals("CENTRE"), "cards locked by the service unlock in Java");
    check(Hands.matches(S1, Hands.context("CCAue", G, 1, "N"), c1), "a revealed card matches its fingerprint");
    check(!Hands.matches(S1, Hands.context("CCAue", G, 1, "N"), new Hands.Card(1, "ORDER_FOUR", c1.salt)), "a made-up card does not");
    check(!Hands.matches(S1, Hands.context("CCAue", G, 1, "S"), c1), "nor the same card claimed for another seat");

    check(fails(() -> Hands.unlock(Hands.seatKey("another player's secret".getBytes(StandardCharsets.UTF_8), "CCAue", G), S1, Hands.context("CCAue", G, 1, "N"))), "another seat's key cannot unlock it");
    check(fails(() -> Hands.unlock(k, S1, Hands.context("CCAue", G, 2, "N"))), "a copy moved to another slot cannot be unlocked");
    byte[] t = java.util.Base64.getDecoder().decode(S1.locked); t[50] ^= 1;
    check(fails(() -> Hands.unlock(k, S1.withLocked(java.util.Base64.getEncoder().encodeToString(t)), Hands.context("CCAue", G, 1, "N"))), "a tampered copy cannot be unlocked");
    check(fails(() -> Hands.unlock(k, new Hands.Slot(3, S1.fp, null), Hands.context("CCAue", G, 3, "N"))), "a card not yet sent says so");

    List<Hands.Slot> slots = Arrays.asList(S1, new Hands.Slot(7, S2.fp, null));
    List<Hands.Slot> back = Hands.unwire(Hands.wire(slots));
    check(back.size() == 2 && back.get(0).locked.equals(S1.locked) && back.get(1).locked == null && back.get(1).k == 7, "slots round-trip as action text");
    check(!Hands.wire(slots).contains("ORDER") , "action text holds no card names");
    Hands.Card rc = Hands.unwireCard(Hands.wire(c1));
    check(rc.k == 1 && rc.card.equals(c1.card) && rc.salt.equals(c1.salt), "a revealed card round-trips");
    check(Hands.dealMessage("CCAue", G, 4, "AB", "N", slots).equals("cchand1|CCAue|" + G + "|4|ab|N|1:" + S1.fp + ",7:" + S2.fp), "deal message as the service signs it");
    check(Hands.claimMessage("CCAue", G, "N", PUB).equals("cchand1c|CCAue|" + G + "|N|" + PUB), "claim message as the service signs it");
    check(!Hands.dealSigned("CCAue", G, 4, "ab", "N", slots, java.util.Base64.getEncoder().encodeToString(new byte[64])), "an unsigned deal is refused");

    // the root comes from the player's identity on this computer
    final java.nio.file.Path d1 = java.nio.file.Files.createTempDirectory("vbase-hands"), d2 = java.nio.file.Files.createTempDirectory("vbase-hands");
    byte[] root = vbase.room.Identity.in(d1).secret(Hands.VERSION);
    check(root.length == 32 && Arrays.equals(root, vbase.room.Identity.in(d1).secret(Hands.VERSION)), "the root comes from the identity and stays the same");
    check(!Arrays.equals(root, vbase.room.Identity.in(d1).secret("another purpose")) && !Arrays.equals(root, vbase.room.Identity.in(d2).secret(Hands.VERSION)), "another purpose or player, another root");
    System.setProperty("vbase.identityDir", d1.toString());
    HiddenHands hh = new HiddenHands("CCAue", G);
    check(hh.key().pub.equals(Hands.seatKey(root, "CCAue", G).pub), "HiddenHands uses this player's identity");
    check(hh.open("N", slots).isEmpty(), "another player's cards do not open");
    check(hh.playOk(S1, "N", c1) && !hh.playOk(S1, "S", c1), "HiddenHands checks a play against its slot and seat");

    long t0 = System.nanoTime(); for (int i = 0; i < 200; i++) Hands.unlock(k, S1, Hands.context("CCAue", G, 1, "N"));
    double ms = (System.nanoTime() - t0) / 200e6;
    check(ms < 20, String.format("unlocking a card takes %.2f ms", ms));
    System.out.println(fails == 0 ? "ALL OK" : fails + " FAILED");
    if (fails > 0) System.exit(1);
  }
  interface Body { void run() throws Exception; }
  static boolean fails(Body b) { try { b.run(); return false; } catch (Exception e) { return true; } }
}
