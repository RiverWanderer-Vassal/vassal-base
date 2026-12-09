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
  private static Updates updates;
  private static Settings settings;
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
    updates = new Updates(folder, Collector::httpGet);
    settings = new Settings(folder).load();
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
      settings.load();
      final long now = System.currentTimeMillis();
      final List<Collector.Item> items = collector.collect(now, true, settings);
      final List<String> problems = new ArrayList<>();
      collector.problems.forEach((k, v) -> problems.add((k.isEmpty() ? "" : k + ": ") + v));
      final List<Installs.Copy> copies = Installs.find();
      final List<Updates.Update> ups = updates.find(now, settings.checkUpdates,
        copies.isEmpty() ? "" : copies.get(0).version, settings);
      final List<Collector.Recent> recent = collector.recent(8);
      final List<Collector.Item> fresh = new ArrayList<>();
      final Set<String> seenNow = new HashSet<>();
      for (Collector.Item i : items) {
        seenNow.add(i.toString());
        if (!first && !known.contains(i.toString())) fresh.add(i);
      }
      known.clear();
      known.addAll(seenNow);
      first = false;
      final boolean startsAtLogin = Install.startsAtLogin();
      EventQueue.invokeLater(() -> show(new View(items, problems, fresh, ups, recent, copies, startsAtLogin)));
    } catch (Throwable t) {
      log("tick failed: " + trace(t));
    }
  }

  /** What one tick found, for the menu. */
  static final class View {
    final List<Collector.Item> items;
    final List<String> problems;
    final List<Collector.Item> fresh;
    final List<Updates.Update> updates;
    final List<Collector.Recent> recent;
    final List<Installs.Copy> copies;
    final boolean startsAtLogin;
    View(List<Collector.Item> items, List<String> problems, List<Collector.Item> fresh, List<Updates.Update> updates,
      List<Collector.Recent> recent, List<Installs.Copy> copies, boolean startsAtLogin) {
      this.items = items;
      this.problems = problems;
      this.fresh = fresh;
      this.updates = updates;
      this.recent = recent;
      this.copies = copies;
      this.startsAtLogin = startsAtLogin;
    }
  }

  /** The menu's first line and the tooltip: "3 games wait on you · 1 update". */
  static String summary(int games, int ups) {
    final String g = games == 0 ? "No games wait on you" : games + (games == 1 ? " game waits" : " games wait") + " on you";
    return ups == 0 ? g : g + "  \u00b7  " + ups + (ups == 1 ? " update" : " updates");
  }

  private static void show(View v) {
    final int n = v.items.size();
    tray.setImage(icon(n, !v.updates.isEmpty()));
    tray.setToolTip("Vassal: " + summary(n, v.updates.size()));
    final PopupMenu menu = new PopupMenu();
    final MenuItem head = new MenuItem(summary(n, v.updates.size()));
    head.setEnabled(false);
    menu.add(head);
    // the waiting games
    if (n > 0) menu.addSeparator();
    final long t = System.currentTimeMillis();
    for (Collector.Item i : v.items) {
      final String age = i.entry.since > 0 ? "   " + age(t - i.entry.since) : "";
      final MenuItem mi = new MenuItem(i.entry.label() + age);
      if (i.entry.open == null) mi.setEnabled(false);
      else mi.addActionListener(e -> openGame(i.entry.open, i.entry.since));
      menu.add(mi);
    }
    if (!v.problems.isEmpty()) {
      menu.addSeparator();
      for (String p : v.problems) {
        final MenuItem mi = new MenuItem("Problem: " + p);
        mi.setEnabled(false);
        menu.add(mi);
      }
    }
    // updates: each opens its release page; "Don't remind me" forgets that version
    if (!v.updates.isEmpty()) {
      menu.addSeparator();
      for (Updates.Update u : v.updates) {
        final java.awt.Menu um = new java.awt.Menu("! " + u.text());
        final MenuItem page = new MenuItem("Open the release page");
        page.addActionListener(e -> open(u.page));
        um.add(page);
        final MenuItem skip = new MenuItem("Don't remind me about " + u.label + " " + u.version);
        skip.addActionListener(e -> change(() -> settings.skipped.add(u.key())));
        um.add(skip);
        menu.add(um);
      }
    }
    menu.addSeparator();
    // recent games
    if (!v.recent.isEmpty()) {
      final java.awt.Menu rm = new java.awt.Menu("Recent games");
      for (Collector.Recent r : v.recent) {
        final MenuItem mi = new MenuItem(r.title);
        mi.addActionListener(e -> open(r.open));
        rm.add(mi);
      }
      menu.add(rm);
    }
    // start Vassal's Module Manager: the newest copy, and any other installed version
    if (!v.copies.isEmpty()) {
      final MenuItem openNewest = new MenuItem("Open " + v.copies.get(0).label());
      openNewest.addActionListener(e -> startVassal(v.copies.get(0)));
      menu.add(openNewest);
      if (v.copies.size() > 1) {
        final java.awt.Menu other = new java.awt.Menu("Open another Vassal");
        for (Installs.Copy c : v.copies.subList(1, v.copies.size())) {
          final MenuItem mi = new MenuItem(c.label());
          mi.addActionListener(e -> startVassal(c));
          other.add(mi);
        }
        menu.add(other);
      }
    }
    menu.add(settingsMenu(v));
    menu.addSeparator();
    final MenuItem quit = new MenuItem("Quit");
    quit.addActionListener(e -> {
      log("quit from the menu");
      System.exit(0);
    });
    menu.add(quit);
    tray.setPopupMenu(menu);
    badge(n);
    if (!v.fresh.isEmpty() && settings.notify) {
      final String what = v.fresh.size() == 1 ? v.fresh.get(0).entry.label() : v.fresh.size() + " games";
      tray.displayMessage("Your move", what + (v.fresh.size() == 1 ? " waits on you." : " wait on you."), TrayIcon.MessageType.INFO);
    }
  }

  /** Settings: notices, watched folders, online update checks, start at login. */
  private static java.awt.Menu settingsMenu(View v) {
    final java.awt.Menu sm = new java.awt.Menu("Settings");
    final java.awt.CheckboxMenuItem notify = new java.awt.CheckboxMenuItem("Notify me when a game waits", settings.notify);
    notify.addItemListener(e -> change(() -> settings.notify = notify.getState()));
    sm.add(notify);
    final java.awt.Menu wf = new java.awt.Menu("Watched folders");
    for (String f : new ArrayList<>(settings.folders.keySet())) {
      final java.awt.Menu one = new java.awt.Menu(f);
      final MenuItem stop = new MenuItem("Stop watching");
      stop.addActionListener(e -> change(() -> settings.folders.remove(f)));
      one.add(stop);
      wf.add(one);
    }
    if (!settings.folders.isEmpty()) wf.addSeparator();
    final MenuItem add = new MenuItem("Add a folder\u2026");
    add.addActionListener(e -> addFolder());
    wf.add(add);
    sm.add(wf);
    final java.awt.CheckboxMenuItem online = new java.awt.CheckboxMenuItem("Check online for updates", settings.checkUpdates);
    online.addItemListener(e -> change(() -> settings.checkUpdates = online.getState()));
    sm.add(online);
    final java.awt.CheckboxMenuItem login = new java.awt.CheckboxMenuItem("Start at login", v.startsAtLogin);
    login.setEnabled(jar != null);
    login.addItemListener(e -> log(Install.setStartAtLogin(login.getState(), jar)));
    sm.add(login);
    return sm;
  }

  /** Changes a setting, saves, and redraws at the next tick. */
  private static void change(Runnable r) {
    try {
      r.run();
      settings.save();
    } catch (IOException | RuntimeException x) {
      log("cannot save the settings: " + x);
    }
  }

  /** Asks for a folder where move files arrive (e.g. a shared iCloud, Dropbox or email-attachments folder). */
  private static void addFolder() {
    String chosen = null;
    if (Install.os().equals("mac")) {
      System.setProperty("apple.awt.fileDialogForDirectories", "true");
      final java.awt.FileDialog fd = new java.awt.FileDialog((java.awt.Frame) null, "Watch a folder for move files");
      fd.setVisible(true);
      System.setProperty("apple.awt.fileDialogForDirectories", "false");
      if (fd.getFile() != null) chosen = new File(fd.getDirectory(), fd.getFile()).getAbsolutePath();
    } else {
      final javax.swing.JFileChooser fc = new javax.swing.JFileChooser();
      fc.setDialogTitle("Watch a folder for move files");
      fc.setFileSelectionMode(javax.swing.JFileChooser.DIRECTORIES_ONLY);
      if (fc.showOpenDialog(null) == javax.swing.JFileChooser.APPROVE_OPTION) chosen = fc.getSelectedFile().getAbsolutePath();
    }
    if (chosen != null) {
      final String c = chosen;
      change(() -> settings.folders.put(c, System.currentTimeMillis()));
      log("watching " + c);
    }
  }

  /** Opens a waiting game's file; a move file counts as dealt with until it changes again. */
  private static void openGame(String what, long modified) {
    open(what);
    if (modified > 0 && Files.isRegularFile(Path.of(what))) change(() -> settings.opened.put(what, modified));
  }

  private static void startVassal(Installs.Copy c) {
    try {
      Installs.start(c);
      log("started " + c.label() + " from " + c.start);
    } catch (IOException | RuntimeException x) {
      log("cannot start " + c.start + ": " + x);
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
   * The menu bar picture: the Vassal Plus icon, so the mark reads as Vassal's (Mark, 9 Dec 2026: the plain red count
   * was "not obvious that it is a Vassal badge"); faded when nothing waits, bright with the count in white on a red
   * pill on its right side when games wait, at the smallest size where the number still reads (Mark: "white on red,
   * imposed on the right hand side at the minimum size where the number is still readable"): 9 point bold in an
   * 11 point pill. Two digits and "99+" widen the picture rather than squeeze the number. Drawn at 1x and 2x for
   * Retina; the Mac menu bar is 22 points high.
   */
  static Image icon(int n) { return icon(n, false); }

  /** With updates waiting and no games, the pill shows "!" (Mark, 9 Dec 2026); games waiting always show the count. */
  static Image icon(int n, boolean updates) {
    return new BaseMultiResolutionImage(draw(n, updates, 1), draw(n, updates, 2));
  }

  /** The count as the badge shows it. */
  static String countText(int n) { return n > 99 ? "99+" : String.valueOf(n); }

  /** What the pill says: the count when games wait, "!" when only updates do, nothing otherwise. */
  static String pillText(int n, boolean updates) { return n > 0 ? countText(n) : updates ? "!" : null; }

  /** The picture's width in points: 22, more for a wide count. */
  static int width(int n) {
    final int len = n <= 0 ? 0 : countText(n).length();
    return widthFor(len);
  }

  private static int widthFor(int len) {
    return len <= 1 ? 22 : len == 2 ? 25 : 29;
  }

  static BufferedImage draw(int n, int scale) { return draw(n, false, scale); }

  static BufferedImage draw(int n, boolean updates, int scale) {
    final String t = pillText(n, updates);
    final int h = 22 * scale, w = widthFor(t == null ? 0 : t.length()) * scale;
    final BufferedImage im = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
    final Graphics2D g = im.createGraphics();
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
    final BufferedImage logo = Icon.vassalPlus(scale);
    final int ls = 18 * scale, off = 2 * scale;
    if (logo != null) {
      if (t == null) g.setComposite(java.awt.AlphaComposite.getInstance(java.awt.AlphaComposite.SRC_OVER, 0.55f));
      g.drawImage(logo, off, off, ls, ls, null);
      g.setComposite(java.awt.AlphaComposite.SrcOver);
    } else {
      g.setColor(new Color(128, 128, 128));
      g.setStroke(new java.awt.BasicStroke(2f * scale));
      g.drawOval(off, off, ls, ls);
    }
    if (t != null) {
      g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 9 * scale));
      final FontMetrics fm = g.getFontMetrics();
      final int ph = 11 * scale;
      final int pw = Math.max(ph, fm.stringWidth(t) + 4 * scale);
      final int px = w - pw, py = 0;
      g.setColor(Color.WHITE);                                   // a thin ring, so the pill stands out on the logo
      g.fillRoundRect(px - scale, py, pw + scale, ph + scale, ph + scale, ph + scale);
      g.setColor(new Color(214, 40, 40));
      g.fillRoundRect(px, py + scale / 2, pw - scale / 2, ph, ph, ph);
      g.setColor(Color.WHITE);
      g.drawString(t, px + (pw - scale / 2 - fm.stringWidth(t)) / 2f, py + scale / 2 + (ph - fm.getHeight()) / 2f + fm.getAscent());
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
