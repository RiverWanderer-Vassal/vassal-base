// BASE FILE: from RiverWanderer-Vassal/vassal-base at a release tag. Change it there, not in a copy.
package vbase.fair;

/**
 * DiceService against a running Fair Play service: a local copy (`npm run dev` in fairplay-service, with a test key in
 * .dev.vars). Skipped unless -Dvbase.diceUrl and -Dvbase.diceKey (the copy's public key) are given. Prints ALL OK.
 * Usage: java -Dvbase.diceUrl=http://127.0.0.1:8787 -Dvbase.diceKey=... -cp "out/classes:out/test:$VASSAL_LIB/*" vbase.fair.ServiceTest
 */
public final class ServiceTest {
  private static int fails = 0;

  private static void expect(String what, Object got, Object want) {
    final boolean ok = String.valueOf(want).equals(String.valueOf(got));
    if (!ok) fails++;
    System.out.println((ok ? "ok   " : "FAIL ") + what + ": " + got + (ok ? "" : "   (want " + want + ")"));
  }

  public static void main(String[] args) throws Exception {
    if (System.getProperty("vbase.diceUrl") == null || System.getProperty("vbase.diceKey") == null) {
      System.out.println("SKIPPED: no -Dvbase.diceUrl and -Dvbase.diceKey (a local Fair Play service)");
      System.out.println("ALL OK");
      return;
    }
    final String module = System.getProperty("vbase.diceModule", "Waterloo200");
    final String game = DiceService.newGame(module, "vassal-base test");
    expect("a game id", game.matches("[0-9a-f]{16,}"), true);
    final String h1 = Fair.actionHash(FairPlay.RollCommand.core("first", 2, 6));
    final DiceService.Roll r1 = DiceService.roll(game, 1, h1, 1);
    expect("roll 1", r1.n, 1);
    expect("signed by the service", Fair.signed(Fair.message(module, game, r1.n, h1, r1.seed), r1.sig), true);
    final DiceService.Roll again = DiceService.roll(game, 1, h1, 1);
    expect("the same roll asked again gives the same seed", again.seed, r1.seed);
    final String h2 = Fair.actionHash(FairPlay.RollCommand.core("second", 1, 10));
    final DiceService.Roll r2 = DiceService.roll(game, 1, h2, 1);
    expect("another roll with a used number takes the next", r2.n, 2);
    expect("the record knows the last number", DiceService.lastIssued(game), 2);
    try {
      DiceService.roll(game, 9, Fair.actionHash("gap"), 1);
      expect("a gap is put right from the record", DiceService.lastIssued(game), 3);
    }
    catch (DiceService.Refused e) { expect("a gap", e.status, "put right"); }
    try { DiceService.newGame("NoSuchModule", "x"); expect("an unknown module is refused", "accepted", "refused"); }
    catch (DiceService.Refused e) { expect("an unknown module is refused", e.status, 400); }
    expect("audit address", DiceService.auditUrl(game).endsWith("/games/" + game + "/audit"), true);

    System.out.println(fails == 0 ? "ALL OK" : fails + " FAILED");
    System.exit(fails == 0 ? 0 : 1);
  }
}
