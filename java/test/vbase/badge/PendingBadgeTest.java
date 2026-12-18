// BASE FILE: from RiverWanderer-Vassal/vassal-base at a release tag. Change it there, not in a copy.
package vbase.badge;

import java.nio.file.Files;
import java.nio.file.Path;

/** The badge switch, offline: turning on writes the module's line, off removes only it; the join test. Prints ALL OK. */
public final class PendingBadgeTest {
  private static int fails = 0;
  private static void expect(String what, Object got, Object want) {
    final boolean ok = String.valueOf(want).equals(String.valueOf(got));
    if (!ok) fails++;
    System.out.println((ok ? "ok   " : "FAIL ") + what + ": " + got + (ok ? "" : "   (want " + want + ")"));
  }

  public static void main(String[] args) throws Exception {
    final Path tmp = Files.createTempDirectory("badge-test");
    System.setProperty("vbase.pending.appData", tmp.toString());
    System.setProperty("vbase.test", "true");
    PendingBadge.worker = Runnable::run;   // the work at once, on this thread

    final PendingBadge b = new PendingBadge(new PendingBadge.Host() {
      @Override public String source() { return "testgame"; }
      @Override public String label() { return "Test Game"; }
      @Override public String version() { return "1.2.3"; }
    });
    expect("no helper yet: the player is asked", PendingBadge.helperInstalled(), false);
    vbase.pending.Pending.report("other", "Other Game", java.util.List.of());   // another module's line
    b.apply(true);
    final Path f = vbase.pending.Pending.file("testgame");
    expect("on: the module's line is written", Files.isRegularFile(f), true);
    final String s = Files.readString(f);
    expect("with its version and releases", s.contains("\"version\"") && s.contains("1.2.3") && s.contains("vassal-module-issues"), true);
    expect("and its tag is the key", s.contains("\"tag\"") && s.contains("testgame"), true);
    b.apply(true);
    expect("turning on twice changes nothing", Files.readString(f), s);
    b.apply(false);
    expect("off: the module's line goes", Files.exists(f), false);
    expect("another module's line stays", Files.isRegularFile(vbase.pending.Pending.file("other")), true);

    expect("never asked on this computer: no last answer", PendingBadge.lastAnswer(), null);
    PendingBadge.saveAnswer(false);
    expect("a No in one module is the last answer for the next", PendingBadge.lastAnswer(), false);
    PendingBadge.saveAnswer(true);
    expect("and a later Yes replaces it", PendingBadge.lastAnswer(), true);

    final Path cur = vbase.pending.Install.dir().resolve("current.txt");
    Files.createDirectories(cur.getParent());
    Files.writeString(cur, "vassal-pending-helper-1.jar\n");
    expect("a helper from another module: this one joins without asking", PendingBadge.helperInstalled(), true);

    expect("the question names the module", b.t("badge.ask", "Test Game").contains("new version of Test Game"), true);
    expect("the preference reads in English", b.t("badge.pref").startsWith("Show my waiting games"), true);
    expect("under test the tray is taken as there", PendingBadge.trayAvailable(), true);
    PendingBadge.trayOverride = false;
    expect("a desktop with no tray: the helper is not offered", PendingBadge.trayAvailable(), false);
    PendingBadge.trayOverride = null;
    expect("and the player is told why", b.t("badge.noTray").contains("no system tray"), true);
    vbase.room.TurnBased.badge(null, null);
    System.out.println(fails == 0 ? "ALL OK" : fails + " FAILED");
    System.exit(fails > 0 ? 1 : 0);
  }
}
