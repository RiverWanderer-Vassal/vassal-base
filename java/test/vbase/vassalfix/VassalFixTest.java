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
    expect("the space above it is clear (Mark: transparent)", (boxed.getRGB(256, 52) >>> 24) == 0, true);
    final int below = boxed.getRGB(140, 440);   // under the picture, left of the badge
    expect("and below it, but for the shadow", (below >>> 24) < 60, true);
    final int onBadge = boxed.getRGB(256 + 150, 256 + 100);   // the badge sits on the picture's corner
    expect("Vassal's badge sits on the picture's bottom right", (onBadge >>> 24) == 255, true);

    // Windows and Linux: the same tile on the module's windows, at each size those systems ask for
    final java.util.List<java.awt.Image> icons = ModuleIcon.windowIcons("Example Game", square);
    expect("a window icon at every size Windows and Linux ask for", icons.size(), ModuleIcon.WINDOW_SIZES.length);
    boolean sized = true;
    for (int i = 0; i < icons.size(); i++) {
      sized &= icons.get(i).getWidth(null) == ModuleIcon.WINDOW_SIZES[i] && icons.get(i).getHeight(null) == ModuleIcon.WINDOW_SIZES[i];
    }
    expect("each window icon is square at its size", sized, true);
    final BufferedImage w32 = (BufferedImage) icons.get(3), w256 = (BufferedImage) icons.get(icons.size() - 1);
    expect("the window icon fills its square (no Apple grid margin)", (w256.getRGB(128, 4) >>> 24) == 255 && (w256.getRGB(4, 128) >>> 24) == 255, true);
    expect("the window icon keeps rounded corners", (w256.getRGB(0, 0) >>> 24) == 0, true);
    final BufferedImage w16 = (BufferedImage) icons.get(0);
    final int plainCorner = w16.getRGB(12, 12);
    expect("no badge on the smallest icons", ((plainCorner >> 8) & 0xFF) < 200 || ((plainCorner >> 16) & 0xFF) < 200, true);
    int pale = 0;   // the badge's pale disc at the lower right (the test picture has no pale pixels of its own there)
    for (int y = 20; y < 32; y++) for (int x = 20; x < 32; x++) {
      final int c = w32.getRGB(x, y);
      if (((c >> 16) & 0xFF) > 220 && ((c >> 8) & 0xFF) > 220 && (c & 0xFF) > 220) pale++;
    }
    expect("the badge on icons from 32 px", pale > 10, true);
    if (!java.awt.GraphicsEnvironment.isHeadless() && !VassalFix.isMac()) {
      final javax.swing.JFrame early = new javax.swing.JFrame("early");
      final java.util.concurrent.atomic.AtomicReference<javax.swing.JFrame> later = new java.util.concurrent.atomic.AtomicReference<>();
      javax.swing.SwingUtilities.invokeAndWait(() -> { early.pack(); early.setVisible(true); });
      ModuleIcon.setWindowIcons("Example Game", square);
      javax.swing.SwingUtilities.invokeAndWait(() -> { });   // the icons are put on in a later event
      javax.swing.SwingUtilities.invokeAndWait(() -> { final javax.swing.JFrame f = new javax.swing.JFrame("later"); f.pack(); f.setVisible(true); later.set(f); });
      Thread.sleep(500);
      javax.swing.SwingUtilities.invokeAndWait(() -> { });
      expect("a window open before gets the module's icons", early.getIconImages().size(), ModuleIcon.WINDOW_SIZES.length);
      expect("a window opened after gets them too", later.get().getIconImages().size(), ModuleIcon.WINDOW_SIZES.length);
      javax.swing.SwingUtilities.invokeAndWait(() -> { early.dispose(); later.get().dispose(); });
    }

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
      for (int i = 0; i < icons.size(); i++) ImageIO.write((BufferedImage) icons.get(i), "png", new File(args[0], "vassalfix-window-" + ModuleIcon.WINDOW_SIZES[i] + ".png"));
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
