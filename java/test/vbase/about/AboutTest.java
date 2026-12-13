// BASE FILE: from RiverWanderer-Vassal/vassal-base at a release tag. Change it there, not in a copy.
package vbase.about;

import java.awt.Component;
import java.awt.Container;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.EnumSet;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JEditorPane;
import javax.swing.SwingUtilities;

/**
 * The About pattern (docs/about.md): notice and heading text, the Privacy page's sections, box covers lifting on
 * hover, and the About window's parts. The window part needs a display (build.sh runs it under xvfb-run on Linux).
 * Prints ALL OK or the failures, and exits 1 on a failure.
 */
public final class AboutTest {
  private static int fails = 0;

  private static void expect(String what, Object got, Object want) {
    final boolean ok = String.valueOf(want).equals(String.valueOf(got));
    if (!ok) fails++;
    System.out.println((ok ? "ok   " : "FAIL ") + what + ": " + got + (ok ? "" : "   (want " + want + ")"));
  }

  public static void main(String[] args) throws Exception {
    // heading and notice
    expect("heading", About.heading("Richard Borg", "Commands & Colors: Napoleonics"),
      "A Vassal module for Richard Borg's Commands &amp; Colors: Napoleonics.");
    expect("heading, no designer", About.heading(null, "Example Game"), "A Vassal module for Example Game.");
    final List<String> gmt = About.notice("GMT Games", "Fan Creation Policy", "https://www.gmtgames.com/t-licensing.aspx", "Here I Stand", "Ed Beach");
    expect("notice: three lines", gmt.size(), 3);
    expect("notice: policy linked", gmt.get(0), "Produced under GMT Games' <a href='https://www.gmtgames.com/t-licensing.aspx'>Fan Creation Policy</a>.");
    expect("notice: copyright", gmt.get(1), "All original game content for Here I Stand is copyright and TM GMT Games, and may be used only under that policy.");
    expect("notice: unofficial once", gmt.get(2), "Unofficial: not a GMT Games product, and not endorsed by GMT Games or Ed Beach.");
    final List<String> none = About.notice("Vento Nuovo Games", null, null, "Waterloo 200", "Emanuele Santandrea");
    expect("notice without a policy: two lines", none.size(), 2);
    expect("notice without a policy: whose", none.get(0), "All original game content for Waterloo 200 is copyright Vento Nuovo Games.");
    long unofficial = String.join(" ", gmt).toLowerCase().split("unofficial", -1).length - 1;
    expect("'unofficial' said once", unofficial, 1);

    // Privacy: only the module's features, in order
    final String all = Privacy.html("A. Maker", Privacy.all(), "13 December 2026");
    final String[] order = {"made and run by A. Maker", ">Secure dice", ">Reporting a problem", ">Game files sent for support",
      ">How it is used", ">Server records", ">Turn-based games and Discord", ">Your data", "Last updated: 13 December 2026."};
    int at = -1;
    boolean inOrder = true;
    for (final String o : order) { final int i = all.indexOf(o); if (i <= at) { inOrder = false; System.out.println("  out of order or missing: " + o); } at = i; }
    expect("privacy: every section, in order", inOrder, true);
    expect("privacy: no passwords", all.toLowerCase().contains("password"), false);
    final String few = Privacy.html("A. Maker", EnumSet.of(Privacy.Feature.REPORTS), "1 January 2027");
    expect("privacy: no dice section without dice", few.contains("Secure dice"), false);
    expect("privacy: no turn-based without it", few.contains("Turn-based"), false);
    expect("privacy: server records with reports", few.contains("Server records"), true);
    final String status = Privacy.html("A. Maker", EnumSet.of(Privacy.Feature.DISCORD_STATUS), "1 January 2027");
    expect("privacy: Discord status alone", status.contains("Discord status</h3><p style='margin:0'>Your Discord status can show"), true);
    expect("privacy: no server records without a server feature", status.contains("Server records"), false);

    // box covers: the box under the pointer lifts, and all of it opens its page while it is up
    final BufferedImage img = new BufferedImage(400, 200, BufferedImage.TYPE_INT_RGB);
    final BufferedImage cover = new BufferedImage(74, 100, BufferedImage.TYPE_INT_RGB);
    final Box front = Box.rect(100, 50, 60, 100, "https://example.org/front", "Front box").lift(cover, 120, 100, 120, 0);
    final Box back = Box.rect(40, 50, 60, 100, "https://example.org/back", "Back box").lift(cover, 70, 100, 120, 0);
    final Picture pic = new Picture(img, List.of(front, back), 800, 800);
    expect("picture not scaled up", pic.getPreferredSize().width + "x" + pic.getPreferredSize().height, "400x200");
    pic.hover(new Point2D.Double(50, 100));
    expect("hover lifts the back box", pic.lifted() == back, true);
    // (110, 100) is in the front box's visible area, but also on the lifted back box (70 +- 44): the lifted one keeps it
    pic.hover(new Point2D.Double(110, 100));
    expect("a lifted box stays up on any part of it", pic.lifted() == back, true);
    expect("click opens the lifted box", pic.at(new Point2D.Double(110, 100)).url(), "https://example.org/back");
    expect("tooltip names it", pic.getToolTipText(), "Back box");
    pic.hover(new Point2D.Double(150, 100));
    expect("off it, the box under the pointer lifts", pic.lifted() == front, true);
    pic.hover(null);
    expect("leaving drops it", pic.lifted() == null, true);
    expect("nothing to open off the boxes", pic.at(new Point2D.Double(300, 20)) == null, true);
    final Picture small = new Picture(img, List.of(), 200, 200);
    expect("picture scaled down to fit", small.getPreferredSize().width + "x" + small.getPreferredSize().height, "200x100");

    // the window (needs a display)
    if (!java.awt.GraphicsEnvironment.isHeadless()) {
      SwingUtilities.invokeAndWait(() -> {
        final About.Spec s = new About.Spec().name("Example Game").picture(img).box(front).box(back)
          .heading(About.heading("A. Designer", "Example Game")).notice(gmt)
          .credits("<p>Credits</p>").findCopy("https://example.org/buy").licence("Line one\nline two\n\nPara two")
          .privacy(all);
        final JDialog d = About.build(null, s);
        expect("title", d.getTitle(), "About Example Game");
        expect("buttons in order", labels(find(d.getContentPane(), "aboutButtons")), "Credits, Find a copy, Licence, Privacy, Close");
        final JEditorPane t = (JEditorPane) find(d.getContentPane(), "aboutText");
        expect("text wraps at the picture's width or wider", t.getPreferredSize().width >= 400, true);
        expect("policy link in the text", t.getText().contains("t-licensing.aspx"), true);
        expect("Vassal badge in the footer", find(d.getContentPane(), "vassalBadge") != null, true);
        final JDialog guest = About.build(null, new About.Spec().name("G").heading("h").licence("x"));
        expect("Guest: no Find a copy, no picture", labels(find(guest.getContentPane(), "aboutButtons")), "Licence, Close");
        expect("licence as paragraphs", About.plain("a\nb\n\nc &"), "<p>a<br>b</p><p>c &amp;</p>");
        d.dispose();
        guest.dispose();
      });
    }

    System.out.println(fails == 0 ? "ALL OK" : fails + " FAILED");
    if (fails > 0) System.exit(1);
    System.exit(0);
  }

  static Component find(Container c, String name) {
    for (final Component k : c.getComponents()) {
      if (name.equals(k.getName())) return k;
      if (k instanceof Container) { final Component f = find((Container) k, name); if (f != null) return f; }
    }
    return null;
  }

  static String labels(Component c) {
    final StringBuilder b = new StringBuilder();
    if (c instanceof Container) for (final Component k : ((Container) c).getComponents()) {
      if (k instanceof JButton) b.append(b.length() == 0 ? "" : ", ").append(((JButton) k).getText());
    }
    return b.toString();
  }
}
