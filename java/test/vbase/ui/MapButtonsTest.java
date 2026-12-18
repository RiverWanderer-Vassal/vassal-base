// BASE FILE: from RiverWanderer-Vassal/vassal-base at a release tag. Change it there, not in a copy.
package vbase.ui;

import java.awt.Dimension;
import java.awt.Insets;
import java.awt.Point;
import java.awt.Rectangle;
import java.util.List;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;

/** The map buttons and hand windows (docs/map-and-hands.md). The window parts need a display. Prints ALL OK. */
public final class MapButtonsTest {
  private static int fails = 0;

  private static void expect(String what, Object got, Object want) {
    final boolean ok = String.valueOf(want).equals(String.valueOf(got));
    if (!ok) fails++;
    System.out.println((ok ? "ok   " : "FAIL ") + what + ": " + got + (ok ? "" : "   (want " + want + ")"));
  }

  public static void main(String[] args) throws Exception {
    // the whole map's zoom
    expect("whole map: fits the narrower side", MapButtons.wholeZoom(new Dimension(1000, 500), new Dimension(2000, 2000)), 0.25);
    expect("whole map: never zooms in past 1", MapButtons.wholeZoom(new Dimension(3000, 3000), new Dimension(2000, 1000)), 1.0);
    expect("buttons at the viewport's top right", MapButtons.place(new Rectangle(100, 50, 800, 600), 30), new Point(860, 60));

    // hand windows: kept on a screen, fitted the first time
    final List<Rectangle> laptop = List.of(new Rectangle(0, 25, 1440, 850));
    expect("a window left on a monitor that is gone comes back", HandWindows.onScreen(new Rectangle(2000, 300, 600, 400), laptop),
      new Rectangle(840, 300, 600, 400));
    expect("never larger than the screen", HandWindows.onScreen(new Rectangle(0, 0, 3000, 2000), laptop), new Rectangle(0, 25, 1440, 850));
    final List<Rectangle> two = List.of(new Rectangle(0, 25, 1440, 850), new Rectangle(1440, 0, 2560, 1440));
    expect("stays on the monitor it is mostly on", HandWindows.onScreen(new Rectangle(1500, 100, 800, 600), two), new Rectangle(1500, 100, 800, 600));
    expect("first size: the contents and the frame", HandWindows.firstSize(new Dimension(600, 200), new Insets(28, 0, 0, 0), new Rectangle(0, 0, 1440, 900)),
      new Dimension(604, 232));
    expect("first size: at most most of the screen", HandWindows.firstSize(new Dimension(4000, 3000), new Insets(0, 0, 0, 0), new Rectangle(0, 0, 1440, 900)),
      new Dimension(1152, 720));
    expect("bounds kept as text", HandWindows.parse(HandWindows.format(new Rectangle(1, 2, 3, 4))), new Rectangle(1, 2, 3, 4));
    expect("nonsense kept: none", HandWindows.parse("x,1"), null);

    if (!java.awt.GraphicsEnvironment.isHeadless()) {
      final int[] pressed = new int[4];
      final MapButtons[] b = { null };
      final JFrame[] f = { null };
      SwingUtilities.invokeAndWait(() -> {
        final JPanel map = new JPanel();
        map.setPreferredSize(new Dimension(3000, 2000));
        final JScrollPane sp = new JScrollPane(map);
        f[0] = new JFrame("map");
        f[0].setContentPane(sp);
        b[0] = MapButtons.attach(map, new MapButtons.Actions() {
          @Override public void zoomIn() { pressed[0]++; }
          @Override public void zoomOut() { pressed[1]++; }
          @Override public void whole() { pressed[2]++; }
        }, () -> pressed[3]++);
        f[0].setSize(900, 700);
        f[0].setVisible(true);
      });
      Thread.sleep(400);
      SwingUtilities.invokeAndWait(() -> {
        final java.awt.Container lp = f[0].getRootPane().getLayeredPane();
        expect("buttons float over the map", b[0].getParent() == lp, true);
        expect("four buttons with the comment", b[0].count(), 4);
        final Rectangle vp = SwingUtilities.convertRectangle(f[0].getContentPane(), ((JScrollPane) f[0].getContentPane()).getViewport().getBounds(), lp);
        expect("at the map's top right", b[0].getX() + b[0].getWidth() <= vp.x + vp.width && b[0].getX() > vp.x + vp.width - 60 && b[0].getY() < vp.y + 20, true);
        for (int i = 0; i < 4; i++) b[0].press(b[0].hit(new Point(MapButtons.at(i).x + 5, MapButtons.at(i).y + 5)));
        expect("each button does its job", pressed[0] + "," + pressed[1] + "," + pressed[2] + "," + pressed[3], "1,1,1,1");
        f[0].setSize(1100, 760);
      });
      Thread.sleep(400);
      SwingUtilities.invokeAndWait(() -> {
        final java.awt.Container lp = f[0].getRootPane().getLayeredPane();
        final Rectangle vp = SwingUtilities.convertRectangle(f[0].getContentPane(), ((JScrollPane) f[0].getContentPane()).getViewport().getBounds(), lp);
        expect("follows the window's size", b[0].getX() + b[0].getWidth() + MapButtons.MARGIN, vp.x + vp.width);
        f[0].dispose();
      });

      // a hand window: fitted the first time, then kept where the player left it
      final String prefix = "vbase-test-" + System.nanoTime();
      final JFrame[] h = { null };
      SwingUtilities.invokeAndWait(() -> {
        final JPanel hand = new JPanel();
        h[0] = new JFrame("hand");
        h[0].setContentPane(hand);
        h[0].setBounds(100, 100, 300, 200);
        HandWindows.manage(hand, prefix, "Blue hand", () -> new Dimension(500, 150));
        h[0].setVisible(true);
      });
      Thread.sleep(500);
      SwingUtilities.invokeAndWait(() -> {
        expect("first time: fitted to the cards", h[0].getWidth() >= 500 && h[0].getWidth() < 540, true);
        h[0].setBounds(200, 150, 640, 300);
      });
      Thread.sleep(900);
      SwingUtilities.invokeAndWait(() -> { h[0].setVisible(false); h[0].setBounds(0, 0, 100, 100); h[0].setVisible(true); });
      Thread.sleep(500);
      SwingUtilities.invokeAndWait(() -> {
        expect("opens again as the player left it", h[0].getWidth() + "x" + h[0].getHeight(), "640x300");
        h[0].dispose();
      });
      java.util.prefs.Preferences.userRoot().node(prefix).removeNode();
    }
    System.out.println(fails == 0 ? "ALL OK" : fails + " FAILED");
    System.exit(fails == 0 ? 0 : 1);
  }
}
