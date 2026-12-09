// BASE FILE: from RiverWanderer-Vassal/vassal-base at a release tag. Change it there, not in a copy.
package vbase.pending;

import java.awt.AWTException;
import java.awt.Color;
import java.awt.Desktop;
import java.awt.EventQueue;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Image;
import java.awt.MenuItem;
import java.awt.PopupMenu;
import java.awt.RenderingHints;
import java.awt.SystemTray;
import java.awt.Taskbar;
import java.awt.TrayIcon;
import java.awt.image.BaseMultiResolutionImage;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.RandomAccessFile;
import java.io.StringWriter;
import java.net.URI;
import java.nio.channels.FileLock;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * The pending-moves helper: a small program of its own, outside Vassal, that shows in the Mac menu bar (the system
 * tray on Windows and Linux) how many games wait on the player, lists them, opens one when clicked, and says when a
 * new one arrives. It runs from its own jar, made and installed by a module ({@link Install}), and starts at login.
 * Every {@value #TICK_SECONDS} seconds it reads the pending folder ({@link Collector}); the game servers are asked
 * only as often as each source says.
 * <p>
 * One helper per user (a lock on {@code helper.lock}). It restarts itself when a module installs a newer jar, and
 * quits when the {@code quit} file appears (written by {@link Install#uninstall}). It writes {@code helper.log} in the
 * pending folder.
 */
public final class Helper {
  private Helper() { }

  /** This helper's version: vassal-base's, raised with each release that changes the helper. */
  public static final String VERSION = "0.5.0";
  static final int TICK_SECONDS = 20;

  private static Path folder;
  private static TrayIcon tray;
  private static Collector collector;
  private static final Set<String> known = new HashSet<>();
  private static boolean first = true;
  private static long jarTime;
  private static Path jar;

  public static void main(String[] args) throws Exception {
    folder = Pending.folder();
    Files.createDirectories(folder);
    final RandomAccessFile lockFile = new RandomAccessFile(folder.resolve("helper.lock").toFile(), "rw");
    final FileLock lock = lockFile.getChannel().tryLock();
    if (lock == null) {
      log("another helper is running; leaving");
      return;
    }
    Files.deleteIfExists(folder.resolve("quit"));
    jar = ownJar();
    jarTime = jar == null ? 0 : Files.getLastModifiedTime(jar).toMillis();
    log("helper " + VERSION + " starting, folder " + folder + ", java " + System.getProperty("java.version"));
    if (GraphicsEnvironment.isHeadless() || !SystemTray.isSupported()) {
      log("no menu bar or tray on this system; leaving");
      return;
    }
    collector = new Collector(folder);
    EventQueue.invokeAndWait(() -> {
      tray = new TrayIcon(icon(0), "Vassal: no games waiting");
      tray.setImageAutoSize(false);
      try {
        SystemTray.getSystemTray().add(tray);
      } catch (AWTException x) {
        log("cannot add the tray icon: " + x);
        System.exit(1);
      }
    });
    final ScheduledExecutorService ex = Executors.newSingleThreadScheduledExecutor();
    ex.scheduleWithFixedDelay(() -> tick(lock), 0, TICK_SECONDS, TimeUnit.SECONDS);
  }

  /** Reads the folder and shows the result; restarts or quits when asked. Never throws (it would stop the timer). */
  private static void tick(FileLock lock) {
    try {
      if (Files.exists(folder.resolve("quit"))) {
        log("quit file found; leaving");
        Files.deleteIfExists(folder.resolve("quit"));
        System.exit(0);
      }
      if (jar != null && Files.isRegularFile(jar) && Files.getLastModifiedTime(jar).toMillis() != jarTime) {
        restart(lock);
        return;
      }
      final List<Collector.Item> items = collector.collect(System.currentTimeMillis(), true);
      final List<String> problems = new ArrayList<>();
      collector.problems.forEach((k, v) -> problems.add((k.isEmpty() ? "" : k + ": ") + v));
      final List<Collector.Item> fresh = new ArrayList<>();
      final Set<String> now = new HashSet<>();
      for (Collector.Item i : items) {
        now.add(i.toString());
        if (!first && !known.contains(i.toString())) fresh.add(i);
      }
      known.clear();
      known.addAll(now);
      first = false;
      EventQueue.invokeLater(() -> show(items, problems, fresh));
    } catch (Throwable t) {
      log("tick failed: " + trace(t));
    }
  }

  private static void show(List<Collector.Item> items, List<String> problems, List<Collector.Item> fresh) {
    final int n = items.size();
    tray.setImage(icon(n));
    tray.setToolTip(n == 0 ? "Vassal: no games waiting" : "Vassal: " + n + (n == 1 ? " game waits" : " games wait") + " on you");
    final PopupMenu menu = new PopupMenu();
    final MenuItem head = new MenuItem(n == 0 ? "No games wait on you" : n + (n == 1 ? " game waits" : " games wait") + " on you");
    head.setEnabled(false);
    menu.add(head);
    if (n > 0) menu.addSeparator();
    final long t = System.currentTimeMillis();
    for (Collector.Item i : items) {
      final String age = i.entry.since > 0 ? "   " + age(t - i.entry.since) : "";
      final MenuItem mi = new MenuItem(i.entry.label() + age);
      if (i.entry.open == null) mi.setEnabled(false);
      else mi.addActionListener(e -> open(i.entry.open));
      menu.add(mi);
    }
    if (!problems.isEmpty()) {
      menu.addSeparator();
      for (String p : problems) {
        final MenuItem mi = new MenuItem("Problem: " + p);
        mi.setEnabled(false);
        menu.add(mi);
      }
    }
    menu.addSeparator();
    final MenuItem folderItem = new MenuItem("Open the pending-moves folder");
    folderItem.addActionListener(e -> open(folder.toString()));
    menu.add(folderItem);
    final MenuItem quit = new MenuItem("Quit (starts again at login)");
    quit.addActionListener(e -> {
      log("quit from the menu");
      System.exit(0);
    });
    menu.add(quit);
    tray.setPopupMenu(menu);
    badge(n);
    if (!fresh.isEmpty()) {
      final String what = fresh.size() == 1 ? fresh.get(0).entry.label() : fresh.size() + " games";
      tray.displayMessage("Your move", what + (fresh.size() == 1 ? " waits on you." : " wait on you."), TrayIcon.MessageType.INFO);
    }
  }

  /** The Dock's badge too, where the helper has a Dock icon (started without apple.awt.UIElement). */
  private static void badge(int n) {
    try {
      if (Taskbar.isTaskbarSupported() && Taskbar.getTaskbar().isSupported(Taskbar.Feature.ICON_BADGE_NUMBER)
        && !Boolean.getBoolean("apple.awt.UIElement")) {
        Taskbar.getTaskbar().setIconBadge(n == 0 ? null : String.valueOf(n));
      }
    } catch (RuntimeException x) {
      // no Dock badge here
    }
  }

  /** "5 min", "3 h", "2 days". */
  static String age(long ms) {
    final Duration d = Duration.ofMillis(Math.max(0, ms));
    if (d.toMinutes() < 1) return "now";
    if (d.toHours() < 1) return d.toMinutes() + " min";
    if (d.toDays() < 1) return d.toHours() + " h";
    return d.toDays() + (d.toDays() == 1 ? " day" : " days");
  }

  /** Opens a file with its program (Vassal for a save, log or module) or a URL in the browser. */
  static void open(String what) {
    try {
      if (what.matches("^[a-zA-Z][a-zA-Z0-9+.-]*://.*")) Desktop.getDesktop().browse(new URI(what));
      else Desktop.getDesktop().open(new File(what));
      log("opened " + what);
    } catch (Exception x) {
      log("cannot open " + what + ": " + x);
    }
  }

  /**
   * The menu bar picture: the Vassal Plus icon, so the mark reads as Vassal's; with games waiting a red dot on its
   * top right, no number (Mark, 9 Dec 2026: "not obvious that it is a Vassal badge ... perhaps no number", as
   * Dropbox does it; the tooltip and the menu give the count). With none it is drawn faded. Drawn at 1x and 2x for
   * Retina; the Mac menu bar is 22 points high.
   */
  static Image icon(int n) {
    return new BaseMultiResolutionImage(draw(n, 1), draw(n, 2));
  }

  static BufferedImage draw(int n, int scale) {
    final int s = 22 * scale;
    final BufferedImage im = new BufferedImage(s, s, BufferedImage.TYPE_INT_ARGB);
    final Graphics2D g = im.createGraphics();
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
    final BufferedImage logo = Icon.vassalPlus(scale);
    final int ls = 18 * scale, off = 2 * scale;
    if (logo != null) {
      if (n == 0) g.setComposite(java.awt.AlphaComposite.getInstance(java.awt.AlphaComposite.SRC_OVER, 0.55f));
      g.drawImage(logo, off, off, ls, ls, null);
      g.setComposite(java.awt.AlphaComposite.SrcOver);
    } else {
      g.setColor(new Color(128, 128, 128));
      g.setStroke(new java.awt.BasicStroke(2f * scale));
      g.drawOval(off, off, ls, ls);
    }
    if (n > 0) {
      final int d = 7 * scale, x = s - d - scale, y = scale;
      g.setColor(Color.WHITE);                                   // a ring, so the dot stands out on any logo colour
      g.fillOval(x - scale, y, d + scale, d + scale);
      g.setColor(new Color(214, 40, 40));
      g.fillOval(x, y + scale / 2, d - scale / 2, d - scale / 2);
    }
    g.dispose();
    return im;
  }

  /** Starts the newer jar a module installed, then leaves; the new one waits for this one's lock. */
  private static void restart(FileLock lock) throws IOException {
    log("a newer helper was installed; restarting");
    final Optional<String> cmd = ProcessHandle.current().info().command();
    final Optional<String[]> a = ProcessHandle.current().info().arguments();
    if (cmd.isPresent() && a.isPresent()) {
      final List<String> c = new ArrayList<>();
      c.add(cmd.get());
      for (String s : a.get()) c.add(s);
      lock.release();
      new ProcessBuilder(c).redirectErrorStream(true)
        .redirectOutput(ProcessBuilder.Redirect.appendTo(folder.resolve("helper-console.log").toFile())).start();
    }
    System.exit(0);
  }

  private static Path ownJar() {
    try {
      final Path p = Path.of(Helper.class.getProtectionDomain().getCodeSource().getLocation().toURI());
      return Files.isRegularFile(p) ? p : null;
    } catch (Exception x) {
      return null;
    }
  }

  static synchronized void log(String s) {
    try {
      if (folder == null) return;
      final Path f = folder.resolve("helper.log");
      if (Files.isRegularFile(f) && Files.size(f) > 256 * 1024) Files.move(f, folder.resolve("helper.old.log"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
      Files.write(f, (LocalDateTime.now().withNano(0) + " " + s + System.lineSeparator()).getBytes(StandardCharsets.UTF_8),
        StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    } catch (IOException x) {
      // nowhere to say it
    }
  }

  private static String trace(Throwable t) {
    final StringWriter w = new StringWriter();
    t.printStackTrace(new PrintWriter(w));
    return w.toString();
  }
}
