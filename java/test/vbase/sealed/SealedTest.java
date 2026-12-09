// BASE FILE: from RiverWanderer-Vassal/vassal-base at a release tag. Change it there, not in a copy.
package vbase.sealed;

import java.nio.charset.StandardCharsets;

/** Sealed, offline: commitments, the locked choice, the commands' text. Prints ALL OK. */
public final class SealedTest {
  private static int fails = 0;
  private static void expect(String what, Object got, Object want) {
    final boolean ok = String.valueOf(want).equals(String.valueOf(got));
    if (!ok) fails++;
    System.out.println((ok ? "ok   " : "FAIL ") + what + ": " + got + (ok ? "" : "   (want " + want + ")"));
  }

  public static void main(String[] args) throws Exception {
    final String what = "Turn 3: strategic air", side = "NATO", text = "F-15C:Norway;B-52:Reserve", salt = "0123456789abcdef";
    final String c = Sealed.commitment(what, side, text, salt);
    expect("a commitment is SHA-256 hex", c.matches("[0-9a-f]{64}"), true);
    expect("the same choice gives the same commitment", Sealed.commitment(what, side, text, salt), c);
    expect("another choice, another commitment", Sealed.commitment(what, side, text + "x", salt).equals(c), false);
    expect("another side, another commitment", Sealed.commitment(what, "Soviet", text, salt).equals(c), false);

    final byte[] mine = "my identity's sealing secret, 32b".getBytes(StandardCharsets.UTF_8);
    final byte[] theirs = "their identity's secret, 32 bytes".getBytes(StandardCharsets.UTF_8);
    final String locked = Sealed.lock(mine, what, side, c, text + "\n" + salt);
    expect("the locked choice holds no plain text", locked.contains("F-15C") || locked.contains("Norway"), false);
    expect("this player opens it", Sealed.unlock(mine, what, side, c, locked), text + "\n" + salt);
    expect("another player cannot", fails(() -> Sealed.unlock(theirs, what, side, c, locked)), true);
    expect("nor under another seal", fails(() -> Sealed.unlock(mine, what, "Soviet", c, locked)), true);
    expect("nor with another commitment", fails(() -> Sealed.unlock(mine, what, side, Sealed.commitment(what, side, "x", salt), locked)), true);

    final Sealed s = new Sealed(null);
    final Sealed.SealCommand sc = new Sealed.SealCommand(what, side, c, locked);
    final Sealed.SealCommand back = (Sealed.SealCommand) s.decode(s.encode(sc));
    expect("a seal round-trips as text", back.what + "|" + back.side + "|" + back.commitment + "|" + back.locked, what + "|" + side + "|" + c + "|" + locked);
    final Sealed.OpenCommand oc = new Sealed.OpenCommand(what, side, "a\tb|c", salt);
    final Sealed.OpenCommand ob = (Sealed.OpenCommand) s.decode(s.encode(oc));
    expect("an opening round-trips, tabs and all", ob.text + "|" + ob.salt, "a\tb|c|" + salt);
    final String salt64 = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";
    final String cp = Sealed.commitment(what, side, "B-52|Reserve", salt64);
    expect("the opening checks against the seal", Sealed.checks(cp, what, side, "B-52|Reserve", salt64), true);
    expect("another choice does not", Sealed.checks(cp, what, side, "B-52|Norway", salt64), false);
    // the same bytes split differently: text "B-52", salt "Reserve|<salt>" (refused: not a seal's salt)
    expect("a \"|\" cannot move the split between choice and salt", Sealed.checks(cp, what, side, "B-52", "Reserve|" + salt64), false);
    expect("a salt that is not a seal's is refused", Sealed.checks(Sealed.commitment(what, side, text, "x"), what, side, text, "x"), false);
    System.out.println(fails == 0 ? "ALL OK" : fails + " FAILED");
    if (fails > 0) System.exit(1);
  }
  interface Body { void run() throws Exception; }
  static boolean fails(Body b) { try { b.run(); return false; } catch (Exception e) { return true; } }
}
