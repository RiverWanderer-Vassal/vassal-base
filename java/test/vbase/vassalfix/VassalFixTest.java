// BASE FILE: from RiverWanderer-Vassal/vassal-base at a release tag. Change it there, not in a copy.
package vbase.vassalfix;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Arrays;
import javax.imageio.ImageIO;
import javax.swing.JLabel;

/**
 * The Vassal fixes' checks that need no module: the Dock link's name and the restarted Player's command, the Dock
 * icon's drawing and the Vassal badge. The checks inside a loaded module (the About's place in the menus, the About
 * box) run in each module family's own tests (vassal-module-core test/CheckVassalFix.java).
 * Usage: java -cp "out/classes:out/test:$VASSAL_LIB/*" vbase.vassalfix.VassalFixTest [out folder for pictures]
 * Prints ALL OK or the failures, and exits 1 on a failure.
 */
public final class VassalFixTest {
  private static int fails = 0;

  private static void expect(String what, Object got, Object want) {
    final boolean ok = String.valueOf(want).equals(String.valueOf(got));
    if (!ok) fails++;
    System.out.println((ok ? "ok   " : "FAIL ") + what + ": " + got + (ok ? "" : "   (want " + want + ")"));
  }

  public static void main(String[] args) throws Exception {
    final boolean mac = System.getProperty("os.name", "").toLowerCase().contains("mac");

    // the Dock's name: the link is named after the module
    expect("Dock link name trimmed", DockName.linkName("  Waterloo 200 "), "Waterloo 200");
    expect("Dock link name without slash or colon", DockName.linkName("Fleet/Series:2"), "Fleet Series 2");
    expect("Dock link name never hidden", DockName.linkName("..x"), "x");
    expect("no Dock link name from nothing", DockName.linkName(" / : "), null);
    expect("the copy's command: the link, the mark, then the Player's own",
      DockName.command("/L/W", new String[] {"-Xmx1G", "-cp", "a", "VASSAL.launch.Player", "--load", "--", "m v.vmod"}),
      Arrays.asList("/L/W", "-D" + DockName.MARK + "=1", "-Xmx1G", "-cp", "a", "VASSAL.launch.Player", "--load", "--", "m v.vmod"));
    if (mac && !java.awt.GraphicsEnvironment.isHeadless()) {   // a Mac with a display: the test flag must stop it
      System.setProperty(DockName.TEST, "true");
      expect("no Dock restart under test", DockName.restart("Example Game"), false);
      expect("no Dock restart under test: why", DockName.outcome, "under test");
    }
    if (!mac) {
      expect("Dock name not offered off a Mac", DockName.offered(), false);
      expect("no Dock restart off a Mac", DockName.restart("Example Game"), false);
      expect("no Dock restart off a Mac: why", DockName.outcome, "not a Mac");
    }

    // the Dock icon's drawing (set only on a Mac; drawn and checked everywhere)
    final BufferedImage splash = ModuleIcon.vassalImage("/images/Splash.png");
    expect("Vassal's splash found", splash != null, true);
    if (splash != null) expect("a copy of Vassal's splash counts as no About picture", ModuleIcon.isStockSplash(splash), true);
    expect("Vassal's logo found for the badge", ModuleIcon.vassalImage("/images/VASSAL-256x256.png") != null, true);
    final BufferedImage square = picture(400, 400);
    expect("a picture of its own is not Vassal's splash", ModuleIcon.isStockSplash(square), false);
    final BufferedImage dock = ModuleIcon.render("Example Game", square, 512, ModuleIcon.Badge.VASSAL);
    final BufferedImage generic = ModuleIcon.render("Example Game", null, 512, ModuleIcon.Badge.VASSAL);
    expect("the Dock icon is 512 px square", dock.getWidth() + "x" + dock.getHeight(), "512x512");
    expect("the Dock icon has a clear margin (Apple's grid)", (dock.getRGB(2, 2) >>> 24) == 0, true);
    expect("the Dock icon's tile is solid", (dock.getRGB(256, 256) >>> 24) == 255 && (generic.getRGB(256, 256) >>> 24) == 255, true);
    expect("a module keeps its colour", ModuleIcon.colourFor("Example Game"), ModuleIcon.colourFor(" Example Game "));
    // a landscape box cover is shown whole on the tile, never cropped at the sides (Waterloo 200's cover lost its W)
    final BufferedImage cover = new BufferedImage(525, 371, BufferedImage.TYPE_INT_RGB);
    final Graphics2D cg = cover.createGraphics();
    cg.setColor(Color.BLUE); cg.fillRect(0, 0, 525, 371);
    cg.setColor(Color.RED); cg.fillRect(0, 0, 20, 371); cg.fillRect(505, 0, 20, 371);
    cg.dispose();
    final BufferedImage boxed = ModuleIcon.render("Example Game", cover, 512, ModuleIcon.Badge.VASSAL);
    final int edge = boxed.getRGB(56, 256);   // just inside the tile's left edge (inset 50 of 512)
    expect("a landscape picture is shown whole, its left edge on the tile", ((edge >> 16) & 0xFF) > 150 && (edge & 0xFF) < 100, true);

    // the badge: Vassal's logo and "Vassal Engine <version>", opening that release's page
    final JLabel badge = (JLabel) VassalFix.vassalBadge(Color.DARK_GRAY);
    expect("the badge names the Vassal Engine and its version", badge.getText(), "Vassal Engine " + VassalFix.vassalVersion());
    expect("the badge has Vassal's logo", badge.getIcon() != null, true);
    expect("the badge opens that Vassal release's page", VassalFix.releaseUrl(),
      "https://github.com/vassalengine/vassal/releases/tag/" + VassalFix.vassalVersion());

    if (args.length > 0 && new File(args[0]).isDirectory()) {
      ImageIO.write(dock, "png", new File(args[0], "vassalfix-icon.png"));
      ImageIO.write(generic, "png", new File(args[0], "vassalfix-icon-generic.png"));
      ImageIO.write(boxed, "png", new File(args[0], "vassalfix-icon-landscape.png"));
    }
    System.out.println(fails == 0 ? "ALL OK" : fails + " FAILURES");
    System.exit(fails == 0 ? 0 : 1);
  }

  private static BufferedImage picture(int w, int h) {
    final BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
    final Graphics2D g = img.createGraphics();
    g.setColor(new Color(40, 90, 60)); g.fillRect(0, 0, w, h);
    g.setColor(Color.ORANGE); g.fillOval(w / 4, h / 4, w / 2, h / 2);
    g.dispose();
    return img;
  }
}
