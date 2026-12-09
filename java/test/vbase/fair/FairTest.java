// BASE FILE: from RiverWanderer-Vassal/vassal-base at a release tag. Change it there, not in a copy.
package vbase.fair;


import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.util.Arrays;
import java.util.Base64;

/**
 * Fair Play's dice, hashes, signatures and roll checks, without the network or a module. A throwaway Ed25519 key made
 * here stands in for the service's. Prints ALL OK.
 * Usage: java -cp "out/classes:out/test:$VASSAL_LIB/*" vbase.fair.FairTest
 */
public final class FairTest {
  private static int fails = 0;

  private static void expect(String what, Object got, Object want) {
    final boolean ok = String.valueOf(want).equals(String.valueOf(got));
    if (!ok) fails++;
    System.out.println((ok ? "ok   " : "FAIL ") + what + ": " + got + (ok ? "" : "   (want " + want + ")"));
  }

  public static void main(String[] args) throws Exception {
    // the same numbers as the C&C UE modules' ccue.engine.Draws and Fair (values from cc-ue-core, 9 Dec 2026)
    final Draws d = new Draws("abc123");
    final StringBuilder s = new StringBuilder();
    for (int i = 0; i < 10; i++) s.append(d.next(6) + 1);
    expect("draws match C&C UE", s, "1521143643");
    expect("action hash matches C&C UE", Fair.actionHash("Combat|4d6"), "5a10c535c29957f909b0c9708a63fc93cf9c4f1f138cd64e168337cdbc1f0c6f");
    expect("dice", Arrays.toString(Draws.dice("abc123", 3, 6)), "[1, 5, 2]");
    expect("message", Fair.message("Mod", "g1", 7, "AB", "s"), "ccdice1|Mod|g1|7|ab|s");

    // a stand-in for the service's key
    final KeyPair kp = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
    final byte[] enc = kp.getPublic().getEncoded();
    Fair.addKey(Fair.hex(Arrays.copyOfRange(enc, enc.length - 32, enc.length)));
    final String module = "ExampleGame", game = "g123", what = "Combat at the farm, turn 3: 4 blocks", seed = Fair.nonce();
    final String hash = Fair.actionHash(FairPlay.RollCommand.core(what, 4, 6));
    final Signature sg = Signature.getInstance("Ed25519");
    sg.initSign(kp.getPrivate());
    sg.update(Fair.message(module, game, 1, hash, seed).getBytes(StandardCharsets.UTF_8));
    final String sig = Base64.getEncoder().encodeToString(sg.sign());
    expect("signed by the service", Fair.signed(Fair.message(module, game, 1, hash, seed), sig), true);
    expect("not signed for another number", Fair.signed(Fair.message(module, game, 2, hash, seed), sig), false);

    final int[] faces = Draws.dice(seed, 4, 6);
    final FairPlay.RollCommand good = new FairPlay.RollCommand("s1", game, 1, what, 4, 6, faces, seed, sig, "");
    expect("a good roll checks out", FairPlay.check(good, module), null);
    final int[] wrong = faces.clone(); wrong[0] = wrong[0] % 6 + 1;
    expect("other dice are caught", FairPlay.check(new FairPlay.RollCommand("s1", game, 1, what, 4, 6, wrong, seed, sig, ""), module), "fair.why.wrongDice");
    expect("another description is caught", FairPlay.check(new FairPlay.RollCommand("s1", game, 1, what + "!", 4, 6, faces, seed, sig, ""), module), "fair.why.badSignature");
    expect("another module is caught", FairPlay.check(good, "OtherGame"), "fair.why.badSignature");
    expect("fewer dice are caught", FairPlay.check(new FairPlay.RollCommand("s1", game, 1, what, 4, 6, new int[] {1}, seed, sig, ""), module), "fair.why.malformed");
    expect("a local roll has nothing to check", FairPlay.check(new FairPlay.RollCommand("s1", "", 0, what, 4, 6, faces, "", "", "fair.why.offline"), module), null);

    // the command as it travels: encoded, decoded, the same roll
    final FairPlay enc2 = new FairPlay(() -> module);
    final String wire = enc2.encode(good);
    final FairPlay.RollCommand back = (FairPlay.RollCommand) enc2.decode(wire);
    expect("travels intact", back.n + " " + back.what + " " + Arrays.toString(back.faces) + " " + back.game, "1 " + what + " " + Arrays.toString(faces) + " " + game);
    expect("still checks out after travelling", FairPlay.check(back, module), null);
    final String tabbed = "Combat\twith a tab";
    final FairPlay.RollCommand tc = (FairPlay.RollCommand) enc2.decode(enc2.encode(new FairPlay.RollCommand("s1", game, 2, tabbed, 1, 6, new int[] {3}, seed, sig, "")));
    expect("a tab in the description survives", tc.what, tabbed);
    final FairPlay.StateCommand st = (FairPlay.StateCommand) enc2.decode(enc2.encode(new FairPlay.StateCommand(game, 5)));
    expect("saved state", st.game + " " + st.last, game + " 5");
    expect("not ours", enc2.decode("+/123/stack"), null);

    // texts
    expect("English", FairPlay.t((FairPlay.Host) null, "fair.note.secured", 12), "Fair Play roll 12");
    expect("apostrophes", FairPlay.t((FairPlay.Host) null, "fair.warn.local", "x", "y").contains("player's computer"), true);
    expect("a module's own words", FairPlay.t(new FairPlay.Host() {
      public String serviceModule() { return module; }
      public String text(String k, Object... a) { return k.equals("fair.note.secured") ? "Jet Fair Play " + a[0] : null; }
    }, "fair.note.secured", 3), "Jet Fair Play 3");

    System.out.println(fails == 0 ? "ALL OK" : fails + " FAILED");
    System.exit(fails == 0 ? 0 : 1);
  }
}
