// BASE FILE: from RiverWanderer-Vassal/vassal-base at a release tag. Change it there, not in a copy.
package vbase.ui;

/** What player text calls Vassal's Preferences on each system. Prints ALL OK or the failures. */
public final class SettingsTest {
  private static int fails = 0;

  private static void expect(String what, Object got, Object want) {
    final boolean ok = String.valueOf(want).equals(String.valueOf(got));
    if (!ok) fails++;
    System.out.println((ok ? "ok   " : "FAIL ") + what + ": " + got + (ok ? "" : "   (want " + want + ")"));
  }

  public static void main(String[] args) {
    expect("macOS 13: Settings", Settings.name("Mac OS X", "13.6"), "Settings");
    expect("macOS 26: Settings", Settings.name("Mac OS X", "26.1"), "Settings");
    expect("macOS 12: Preferences", Settings.name("Mac OS X", "12.7.4"), "Preferences");
    expect("old macOS numbering: Preferences", Settings.name("Mac OS X", "10.15.7"), "Preferences");
    expect("Windows: Preferences", Settings.name("Windows 11", "10.0"), "Preferences");
    expect("Mac: where", Settings.where("Mac OS X", "15.2"), "Settings (Cmd+,)");
    expect("Windows: where", Settings.where("Windows 11", "10.0"), "File > Preferences");
    expect("Linux: where", Settings.where("Linux", "6.8"), "File > Preferences");
    System.out.println(fails == 0 ? "ALL OK" : fails + " FAILED");
    System.exit(fails == 0 ? 0 : 1);
  }
}
