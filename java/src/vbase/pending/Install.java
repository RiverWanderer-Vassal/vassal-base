// BASE FILE: from RiverWanderer-Vassal/vassal-base at a release tag. Change it there, not in a copy.
package vbase.pending;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;

/**
 * Installs the pending-moves helper from inside a module: there is no separate download (Mark, 9 Dec 2026: ship it
 * "with any supporting module"). The module's own copy of this package becomes the helper's jar in
 * {@code <app data>/Vassal Modules/pending-helper}, the helper is set to start at login (a LaunchAgent on a Mac, the
 * Run key on Windows, an autostart entry on Linux) with the Java the module runs on, and it is started. A module
 * carrying an older or equal helper leaves a newer one alone; a newer one replaces it, and the running helper
 * restarts itself on seeing its jar change.
 * <p>
 * Installing puts a login item on the player's computer, so a module calls {@link #ensure} only after the player
 * has said yes (a preference, off until they turn it on, or asked once), and calls {@link #uninstall} when they turn
 * it off. Under test ({@code vbase.test}) it writes files only (moved by {@code vbase.pending.appData} and
 * {@code vbase.pending.home}): no registry, no launchctl, no start.
 * <p>
 * Never throws; returns what happened, for the module's errorLog.
 */
public final class Install {
  private Install() { }

  /** Every class of the helper. The tests check this against the compiled package. */
  static final List<String> CLASSES = Arrays.asList("Json", "Json$P", "Entry", "Pending", "Collector",
    "Collector$Fetch", "Collector$Item", "Helper", "Install", "Icon", "Installs", "Installs$Copy",
    "Settings", "Updates", "Updates$Update", "Collector$Recent", "Helper$View");

  static final String JAR = "vassal-pending-helper.jar";
  static final String MAC_ID = "vbase.pending-helper";
  static final String NAME = "Vassal pending moves";

  /**
   * By hand, from any copy of the package (a module's classes or the helper's own jar):
   * {@code java -cp vassal-pending-helper.jar vbase.pending.Install install|uninstall|status}.
   */
  public static void main(String[] args) {
    final String a = args.length > 0 ? args[0] : "status";
    if (a.equals("install")) System.out.println(ensure(true));
    else if (a.equals("uninstall")) System.out.println(uninstall());
    else {
      final Path jar = dir().resolve(JAR);
      System.out.println("helper jar: " + jar + " (" + (installedVersion(jar) == null ? "not installed" : installedVersion(jar)) + ")");
      System.out.println("pending folder: " + Pending.folder());
      final Collector c = new Collector(Pending.folder());
      for (Collector.Item i : c.collect(System.currentTimeMillis(), false)) System.out.println("waiting: " + i.entry.label());
      c.problems.forEach((k, v) -> System.out.println("problem: " + k + ": " + v));
    }
  }

  public static Path dir() { return Pending.appData().resolve("Vassal Modules").resolve("pending-helper"); }

  /**
   * Installs (or updates) the helper and makes sure it runs.
   *
   * @param start start it now (false: only at the next login)
   * @return a line for the log
   */
  public static String ensure(boolean start) {
    try {
      final Path jar = dir().resolve(JAR);
      String what;
      final String have = installedVersion(jar);
      if (have != null && compare(have, Helper.VERSION) > 0) what = "helper " + have + " (newer) already installed";
      else if (have != null && compare(have, Helper.VERSION) == 0 && !differs(jar)) what = "helper " + have + " already installed";
      else {
        writeJar(jar);
        what = (have == null ? "helper " + Helper.VERSION + " installed" : "helper updated " + have + " -> " + Helper.VERSION);
      }
      final String java = javaCommand();
      final String auto = autostart(java, jar);
      what += "; " + auto;
      if (start && !Boolean.getBoolean("vbase.test")) {
        startNow(java, jar, auto.contains("written"));
        what += "; started";
      }
      return what;
    } catch (Exception x) {
      return "helper not installed: " + x;
    }
  }

  /** Stops the helper and its start at login; the pending folder stays. */
  public static String uninstall() {
    try {
      Files.createDirectories(Pending.folder());
      Files.write(Pending.folder().resolve("quit"), new byte[0]);
      final String os = os();
      if (Boolean.getBoolean("vbase.test")) {
        Files.deleteIfExists(macPlist());
        Files.deleteIfExists(linuxAutostart());
      } else if (os.equals("mac")) {
        final Path plist = macPlist();
        run("launchctl", "bootout", "gui/" + uid(), plist.toString());
        Files.deleteIfExists(plist);
      } else if (os.equals("win")) {
        run("reg", "delete", "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Run", "/v", NAME, "/f");
      } else {
        Files.deleteIfExists(linuxAutostart());
      }
      return "helper stopped and no longer starts at login";
    } catch (Exception x) {
      return "helper not removed: " + x;
    }
  }

  /** Whether the helper starts at login now. */
  static boolean startsAtLogin() {
    try {
      final String os = os();
      if (os.equals("mac")) return Files.isRegularFile(macPlist());
      if (os.equals("win")) return run("reg", "query", "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Run", "/v", NAME) == 0;
      return Files.isRegularFile(linuxAutostart());
    } catch (Exception x) {
      return false;
    }
  }

  /** Turns starting at login on (for this jar, on this Java) or off; the running helper goes on running. */
  static String setStartAtLogin(boolean on, Path jar) {
    try {
      if (on) return autostart(javaCommand(), jar);
      final String os = os();
      if (os.equals("mac")) Files.deleteIfExists(macPlist());   // launchd forgets it at the next login
      else if (os.equals("win")) run("reg", "delete", "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Run", "/v", NAME, "/f");
      else Files.deleteIfExists(linuxAutostart());
      return "no longer starts at login";
    } catch (Exception x) {
      return "start at login not changed: " + x;
    }
  }

  static String os() {
    final String o = System.getProperty("os.name", "").toLowerCase();
    return o.contains("mac") ? "mac" : o.contains("win") ? "win" : "other";
  }

  /** "0.2.0" against "0.10.1", by numbers. */
  static int compare(String a, String b) {
    final String[] x = a.split("\\."), y = b.split("\\.");
    for (int i = 0; i < Math.max(x.length, y.length); i++) {
      final int p = i < x.length ? num(x[i]) : 0, q = i < y.length ? num(y[i]) : 0;
      if (p != q) return Integer.compare(p, q);
    }
    return 0;
  }

  private static int num(String s) {
    try { return Integer.parseInt(s.replaceAll("\\D.*", "")); } catch (NumberFormatException e) { return 0; }
  }

  static String installedVersion(Path jar) {
    if (!Files.isRegularFile(jar)) return null;
    try (JarFile j = new JarFile(jar.toFile())) {
      final Manifest m = j.getManifest();
      return m == null ? null : m.getMainAttributes().getValue("Helper-Version");
    } catch (IOException x) {
      return null;
    }
  }

  /** Whether the installed jar's classes differ from this module's (a rebuild of the same version, e.g. in testing). */
  static boolean differs(Path jar) {
    try (JarFile j = new JarFile(jar.toFile())) {
      for (String c : CLASSES) {
        final String res = "vbase/pending/" + c + ".class";
        final JarEntry e = j.getJarEntry(res);
        if (e == null) return true;
        try (InputStream a = j.getInputStream(e); InputStream b = Install.class.getClassLoader().getResourceAsStream(res)) {
          if (b == null || !java.util.Arrays.equals(a.readAllBytes(), b.readAllBytes())) return true;
        }
      }
      return false;
    } catch (IOException x) {
      return true;
    }
  }

  /** The helper's jar, from this package's classes as the module carries them; written whole, then renamed. */
  static void writeJar(Path jar) throws IOException {
    Files.createDirectories(jar.getParent());
    final Manifest mf = new Manifest();
    mf.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
    mf.getMainAttributes().put(Attributes.Name.MAIN_CLASS, Helper.class.getName());
    mf.getMainAttributes().putValue("Helper-Version", Helper.VERSION);
    final Path tmp = jar.resolveSibling(JAR + ".tmp");
    try (OutputStream fo = Files.newOutputStream(tmp); JarOutputStream jo = new JarOutputStream(fo, mf)) {
      for (String c : CLASSES) {
        final String res = "vbase/pending/" + c + ".class";
        try (InputStream in = Install.class.getClassLoader().getResourceAsStream(res)) {
          if (in == null) throw new IOException("the module lacks " + res);
          jo.putNextEntry(new JarEntry(res));
          in.transferTo(jo);
          jo.closeEntry();
        }
      }
    }
    Files.move(tmp, jar, StandardCopyOption.REPLACE_EXISTING);
  }

  /**
   * The Java this module runs on (Vassal's own), from java.home: not the process's command, which on a Mac with the
   * Dock-name fix is a link named after a module (vbase.vassalfix.DockName). javaw on Windows, so no console shows.
   * Vassal's Java sits inside a versioned install, so {@link #ensure} rewrites the start at login whenever this
   * changes.
   */
  static String javaCommand() {
    final Path bin = Path.of(System.getProperty("java.home"), "bin");
    if (os().equals("win")) {
      final Path w = bin.resolve("javaw.exe");
      return (Files.isRegularFile(w) ? w : bin.resolve("java.exe")).toString();
    }
    return bin.resolve("java").toString();
  }

  static List<String> command(String java, Path jar) { return command(java, jar, os()); }

  static List<String> command(String java, Path jar, String os) {
    final List<String> c = new ArrayList<>();
    c.add(java);
    c.add("-Xmx64m");
    if (os.equals("mac")) {
      c.add("-Dapple.awt.UIElement=true");   // menu bar only, no Dock icon
      c.add("-Xdock:name=" + NAME);
    }
    c.add("-jar");
    c.add(jar.toString());
    return c;
  }

  /** The home folder; {@code vbase.pending.home} moves it (tests). */
  static Path home() {
    final String h = System.getProperty("vbase.pending.home");
    return Path.of(h != null && !h.isEmpty() ? h : System.getProperty("user.home"));
  }

  static Path macPlist() {
    return home().resolve("Library").resolve("LaunchAgents").resolve(MAC_ID + ".plist");
  }

  static Path linuxAutostart() {
    return home().resolve(".config").resolve("autostart").resolve("vassal-pending-helper.desktop");
  }

  /** Writes the start at login, if it changed (a Vassal update can move its Java). */
  static String autostart(String java, Path jar) throws IOException, InterruptedException {
    return autostart(java, jar, os());
  }

  static String autostart(String java, Path jar, String os) throws IOException, InterruptedException {
    final List<String> cmd = command(java, jar, os);
    if (os.equals("mac")) {
      final StringBuilder b = new StringBuilder();
      b.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        .append("<!DOCTYPE plist PUBLIC \"-//Apple//DTD PLIST 1.0//EN\" \"http://www.apple.com/DTDs/PropertyList-1.0.dtd\">\n")
        .append("<plist version=\"1.0\">\n<dict>\n  <key>Label</key><string>").append(MAC_ID).append("</string>\n")
        .append("  <key>ProgramArguments</key>\n  <array>\n");
      for (String s : cmd) b.append("    <string>").append(xml(s)).append("</string>\n");
      b.append("  </array>\n  <key>RunAtLoad</key><true/>\n  <key>ProcessType</key><string>Interactive</string>\n</dict>\n</plist>\n");
      return writeIfChanged(macPlist(), b.toString()) ? "starts at login (LaunchAgent written)" : "starts at login";
    }
    if (os.equals("win")) {
      final StringBuilder v = new StringBuilder();
      for (String s : cmd) v.append(v.length() == 0 ? "" : " ").append('"').append(s).append('"');
      if (Boolean.getBoolean("vbase.test")) return "starts at login (Run key, not written under test)";
      run("reg", "add", "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Run", "/v", NAME, "/t", "REG_SZ", "/d", v.toString(), "/f");
      return "starts at login (Run key)";
    }
    final StringBuilder e = new StringBuilder();
    for (String s : cmd) e.append(e.length() == 0 ? "" : " ").append('"').append(s.replace("\"", "\\\"")).append('"');
    final String desk = "[Desktop Entry]\nType=Application\nName=" + NAME + "\nExec=" + e + "\nX-GNOME-Autostart-enabled=true\n";
    return writeIfChanged(linuxAutostart(), desk) ? "starts at login (autostart entry written)" : "starts at login";
  }

  /** Starts the helper now, detached; a second one leaves at once (the lock), so this is safe to repeat. */
  static void startNow(String java, Path jar, boolean changed) throws IOException, InterruptedException {
    if (os().equals("mac")) {
      // through launchd, so it is not the module's child and outlives Vassal; kickstart (without -k) starts it only
      // when it is not running, e.g. after Quit
      final String gui = "gui/" + uid();
      final boolean loaded = run("launchctl", "print", gui + "/" + MAC_ID) == 0;
      if (loaded && changed) run("launchctl", "bootout", gui, macPlist().toString());
      if (loaded && !changed && run("launchctl", "kickstart", gui + "/" + MAC_ID) == 0) return;
      if (run("launchctl", "bootstrap", gui, macPlist().toString()) == 0) return;
    }
    Files.createDirectories(Pending.folder());
    new ProcessBuilder(command(java, jar)).redirectErrorStream(true)
      .redirectOutput(ProcessBuilder.Redirect.appendTo(Pending.folder().resolve("helper-console.log").toFile())).start();
  }

  private static boolean writeIfChanged(Path f, String text) throws IOException {
    if (Files.isRegularFile(f) && new String(Files.readAllBytes(f), StandardCharsets.UTF_8).equals(text)) return false;
    Pending.writeAtomically(f, text);
    return true;
  }

  private static String xml(String s) {
    return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
  }

  private static String uid() throws IOException, InterruptedException {
    final Process p = new ProcessBuilder("id", "-u").redirectErrorStream(true).start();
    final String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
    p.waitFor();
    return out;
  }

  private static int run(String... cmd) throws IOException, InterruptedException {
    final Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
    p.getInputStream().readAllBytes();
    return p.waitFor();
  }
}
