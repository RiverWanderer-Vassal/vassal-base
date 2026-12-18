// BASE FILE: from RiverWanderer-Vassal/vassal-base at a release tag. Change it there, not in a copy.
package vbase.pending;

import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.jar.JarFile;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The pending-moves reporting and helper, with no screen and no Vassal: files written by modules, servers asked,
 * watched folders, the helper's jar.
 * Usage: java -cp "out/classes:out/test" vbase.pending.PendingTest out
 * Prints ALL OK or the failures, and exits 1 on a failure.
 */
public final class PendingTest {
  private static int fails = 0;

  private static void expect(String what, Object got, Object want) {
    final boolean ok = String.valueOf(want).equals(String.valueOf(got));
    if (!ok) fails++;
    System.out.println((ok ? "ok   " : "FAIL ") + what + ": " + got + (ok ? "" : "   (want " + want + ")"));
  }

  /** A Vengine.jar with only its git.properties, as a Vassal build has. */
  static void writeEngine(Path jar, String version) throws java.io.IOException {
    try (java.util.jar.JarOutputStream jo = new java.util.jar.JarOutputStream(Files.newOutputStream(jar), new java.util.jar.Manifest())) {
      jo.putNextEntry(new java.util.jar.JarEntry("git.properties"));
      jo.write(("git.version=" + version + "\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));
      jo.closeEntry();
    }
  }

  public static void main(String[] args) throws Exception {
    final Path tmp = Files.createTempDirectory("pending-test");
    final Path pf = tmp.resolve("pending");
    System.setProperty("vbase.pending.folder", pf.toString());
    // never the player's own folders: app data and home inside the test folder (Install writes there)
    System.setProperty("vbase.pending.appData", tmp.resolve("appdata").toString());
    System.setProperty("vbase.pending.home", tmp.resolve("home").toString());
    System.setProperty("vbase.test", "true");

    // JSON
    final String js = Json.write(Map.of("a", List.of(1L, "x\"y\n", true), "b", Collections.emptyMap()));
    expect("JSON round trip", Json.parse(js), Json.parse(js.replace("\n", " ")));
    expect("JSON escapes", ((List<?>) ((Map<?, ?>) Json.parse(js)).get("a")).get(1), "x\"y\n");
    expect("JSON unicode", Json.parse("\"\\u00e9t\\u00e9\""), "été");
    boolean threw = false;
    try { Json.parse("{\"a\": }"); } catch (IllegalArgumentException x) { threw = true; }
    expect("bad JSON refused", threw, true);

    // a module reports two games
    final long t0 = 1_800_000_000_000L;
    expect("source id made safe", Pending.safe(" Waterloo 200/x "), "Waterloo-200-x");
    expect("report written", Pending.report("waterloo200", "Waterloo 200", Arrays.asList(
      new Entry("g1", "Waterloo 200", "Full battle", "Anna", t0 + 5000, "/saves/g1.vsav"),
      new Entry("g2", "Waterloo 200", null, null, t0, null))), true);
    final Collector col = new Collector(pf, (u, h) -> { throw new IOException("no network in tests"); });
    List<Collector.Item> got = col.collect(t0 + 10_000, true);
    expect("both games, oldest first", got, "[waterloo200/g2, waterloo200/g1]");
    expect("label", got.get(1).entry.label(), "Waterloo 200: Full battle (Anna)");
    expect("no problems", col.problems, "{}");
    Pending.report("waterloo200", "Waterloo 200", Collections.emptyList());
    expect("report cleared", new Collector(pf).collect(t0, false), "[]");

    // a server: asked when due, its answer used when newer than the module's report
    final int[] asked = {0};
    final String[] answer = {"{\"waiting\": [{\"id\": \"r7\", \"game\": \"CCN\", \"opponent\": \"Bo\", \"since\": 5}]}"};
    final Collector.Fetch fetch = (u, h) -> {
      asked[0]++;
      expect("server header sent", h.get("X-Player"), "tok");
      if (answer[0] == null) throw new IOException("down");
      return answer[0];
    };
    Pending.clock = () -> 1000L;
    Pending.report("ccn", "CCN", Collections.emptyList());
    Pending.server("ccn", "CCN", "https://example.invalid/waiting", 30, Map.of("X-Player", "tok"));
    final Collector sc = new Collector(pf, fetch);
    final long later = 2000L;
    got = sc.collect(later, true);
    expect("server asked once", asked[0], 1);
    expect("server's game listed", got, "[ccn/r7]");
    sc.collect(later + 10_000, true);
    expect("not asked again before 60 s (the least)", asked[0], 1);
    answer[0] = null;
    got = sc.collect(later + 61_000, true);
    expect("asked again when due", asked[0], 2);
    expect("server down: last answer kept", got, "[ccn/r7]");
    expect("server down: said", sc.problems.get("ccn"), "server: down");
    Pending.clock = () -> later + 61_500;
    Pending.report("ccn", "CCN", Collections.emptyList());   // the module, open later, knows better
    expect("a newer module report wins over the server's answer", new Collector(pf, fetch).collect(later + 62_000, false), "[]");

    // asked at once as the helper starts and on Refresh; no timed checks while the player has no unfinished games there,
    // until the module starts again (writes its file) (Mark, 13 Dec 2026)
    final java.nio.file.attribute.FileTime w0 = java.nio.file.attribute.FileTime.fromMillis(1_000L);
    Files.setLastModifiedTime(Pending.file("ccn"), w0);
    answer[0] = "{\"waiting\": [], \"active\": 0}";
    asked[0] = 0;
    sc.askAll = true;
    sc.collect(later + 63_000, true);
    expect("asked at once on start or Refresh", asked[0], 1);
    expect("askAll cleared after the pass", sc.askAll, false);
    sc.collect(later + 63_000 + 3_600_000, true);
    expect("no unfinished games: no timed checks", asked[0], 1);
    Files.setLastModifiedTime(Pending.file("ccn"), java.nio.file.attribute.FileTime.fromMillis(later + 63_000 + 3_700_000));
    sc.collect(later + 63_000 + 3_710_000, true);
    expect("asked again once the module starts", asked[0], 2);
    sc.askAll = true;
    sc.collect(later + 63_000 + 3_720_000, true);
    expect("Refresh asks even an idle one", asked[0], 3);
    answer[0] = "{\"waiting\": [], \"active\": 2}";
    sc.askAll = true;
    sc.collect(later + 63_000 + 3_730_000, true);
    sc.collect(later + 63_000 + 3_730_000 + 300_000, true);
    expect("unfinished games: asked every interval again", asked[0], 5);
    // a module asks now (Pending.refresh: it started, a move was made), whatever the interval
    final long t2 = later + 63_000 + 3_730_000 + 300_000;
    sc.collect(t2 + 10_000, true);
    expect("not due: not asked", asked[0], 5);
    Pending.clock = () -> t2 + 20_000;
    Pending.refresh("ccn");
    sc.collect(t2 + 21_000, true);
    expect("a module's refresh asks at once", asked[0], 6);
    expect("the key works", Pending.serverWorks("ccn"), true);
    // a refused key (signed out, replaced): an empty list, no timed checks, and the module gives a new key
    final Collector.Fetch refuse = (u, h) -> { asked[0]++; throw new IOException("HTTP 401"); };
    Files.setLastModifiedTime(Pending.file("ccn"), w0);   // the module wrote nothing since
    final Collector kc = new Collector(pf, refuse);
    kc.askAll = true;
    expect("a refused key lists nothing", kc.collect(t2 + 30_000, true), "[]");
    expect("and the module knows to give a new key", Pending.serverWorks("ccn"), false);
    kc.collect(t2 + 30_000 + 3_600_000, true);
    expect("a refused key gets no timed checks", asked[0], 7);
    Pending.clock = () -> t2 + 3_700_000;
    Pending.server("ccn", "CCN", "https://example.invalid/waiting", 300, Map.of("X-Player", "tok"));
    new Collector(pf, fetch).collect(t2 + 3_700_001, true);
    expect("a new key is asked at once", asked[0], 8);
    expect("and works", Pending.serverWorks("ccn"), true);

    Pending.remove("ccn");
    Pending.clock = System::currentTimeMillis;

    // a watched folder: files newer than "seen" that match
    final Path drop = tmp.resolve("drop");
    Files.createDirectories(drop);
    final Path oldF = Files.write(drop.resolve("turn1.vlog"), new byte[1]);
    final Path newF = Files.write(drop.resolve("turn2.vlog"), new byte[1]);
    Files.write(drop.resolve("notes.txt"), new byte[1]);
    Files.setLastModifiedTime(oldF, FileTime.fromMillis(t0 - 1000));
    Files.setLastModifiedTime(newF, FileTime.fromMillis(t0 + 1000));
    Pending.watch("his", "Here I Stand", "Here I Stand", drop, "*.vlog", t0);
    got = new Collector(pf).collect(t0, false);
    expect("only the new move file", got, "[his/turn2.vlog]");
    expect("its label", got.get(0).entry.label(), "Here I Stand: turn2");
    expect("it opens the file", got.get(0).entry.open, newF.toAbsolutePath().toString());
    Pending.watch("his", "Here I Stand", "Here I Stand", drop, "*.vlog", t0 + 2000);
    expect("seen: none", new Collector(pf).collect(t0, false), "[]");
    expect("watch kept once", Json.list(Pending.read("his"), "watch").size(), 1);
    Pending.watch("his", "Here I Stand", "Here I Stand", drop, null, 0);
    expect("watch removed", Pending.read("his").containsKey("watch"), false);
    Pending.watch("his", "Here I Stand", "Here I Stand", tmp.resolve("gone"), "*.vlog", 0);
    final Collector gc = new Collector(pf);
    gc.collect(t0, false);
    expect("missing watched folder said", String.valueOf(gc.problems.get("his")).startsWith("watched folder not found"), true);
    Pending.remove("his");

    // files the helper cannot use
    Files.write(Pending.file("bad"), "{nope".getBytes());
    Files.write(Pending.file("future"), "{\"format\": 99, \"waiting\": [{\"id\": \"x\"}]}".getBytes());
    final Collector bc = new Collector(pf);
    expect("bad and newer files skipped", bc.collect(t0, false), "[]");
    expect("bad file said", String.valueOf(bc.problems.get("bad")).startsWith("unreadable"), true);
    expect("newer file said", bc.problems.get("future"), "written by a newer module: update the helper");

    // update checks: full releases only, the module's own tags, newest version
    final String rel = "[{\"tag_name\": \"hereistand-v0.3.45-dev\", \"prerelease\": true, \"html_url\": \"https://x/dev\"},"
      + "{\"tag_name\": \"hereistand-v0.3.44\", \"prerelease\": false, \"html_url\": \"https://x/344\"},"
      + "{\"tag_name\": \"hereistand-v0.3.9\", \"html_url\": \"https://x/309\"},"
      + "{\"tag_name\": \"waterloo200-v0.40.0\", \"html_url\": \"https://x/w\"},"
      + "{\"tag_name\": \"hereistand-v0.4.0\", \"draft\": true, \"html_url\": \"https://x/draft\"}]";
    expect("newest full release of the module", Json.str(Updates.pick(Json.parse(rel), "hereistand"), "html_url"), "https://x/344");
    expect("dev tag is not a version", Updates.versionOf("hereistand-v0.3.45-dev", "hereistand"), null);
    expect("Vassal's own tags", Updates.versionOf("3.8.4", "") + " " + Updates.versionOf("v3.8.5", ""), "3.8.4 3.8.5");
    final int[] gh = {0};
    final Collector.Fetch ghFetch = (u, h) -> {
      gh[0]++;
      if (u.contains("vassalengine")) return u.endsWith("/releases/latest") ? "{\"tag_name\": \"3.8.5\", \"html_url\": \"https://v/385\"}" : "too long";
      return rel;
    };
    Pending.module("his2", "Here I Stand", "0.3.40", "RiverWanderer-Vassal/vassal-module-issues", "hereistand");
    final Settings st = new Settings(pf).load();
    final Updates upd = new Updates(pf, ghFetch);
    List<Updates.Update> ups = upd.find(t0, true, "3.8.4", st);
    expect("updates: Vassal and the module", ups, "[vassal 3.8.5, hereistand 0.3.44]");
    expect("their pages", ups.get(0).page, "https://github.com/vassalengine/vassal/releases/tag/3.8.5");
    expect("asked GitHub once per repository", gh[0], 2);
    upd.find(t0 + 3600_000L, true, "3.8.4", st);
    expect("not asked again within a day", gh[0], 2);
    // a failure kept by an older helper is asked again at once
    final Path uc = pf.resolve("cache").resolve("updates.json");
    final String keep = new String(Files.readAllBytes(uc));
    Files.write(uc, ("{\"vassal\": {\"tried\": " + (t0 + 3600_000L) + ", \"error\": \"answer too long\"}}").getBytes());
    expect("an older helper's failure is asked again", upd.find(t0 + 7200_000L, true, "3.8.4", st).toString().contains("vassal 3.8.5"), true);
    expect("asked again (Vassal, and the module the file no longer holds)", gh[0], 4);
    Files.write(uc, keep.getBytes());
    expect("up to date: no line", upd.find(t0, false, "3.8.5", st).size(), 1);
    st.skipped.add("hereistand 0.3.44");
    expect("Don't remind me", upd.find(t0, false, "3.8.4", st), "[vassal 3.8.5]");
    st.skipped.clear();
    Pending.remove("his2");
    expect("summary", Helper.summary(3, 1), "3 games wait on you  \u00b7  1 update");
    expect("summary, nothing", Helper.summary(0, 0), "No games wait on you");
    expect("mouseover names the helper and its version", Helper.tooltip(0, 0), "Vassal Helper " + Helper.VERSION + "\nNo games wait on you");

    // recent games, newest first, only files that exist
    final Path g1 = Files.write(tmp.resolve("g1.vsav"), new byte[1]), g2 = Files.write(tmp.resolve("g2.vsav"), new byte[1]);
    Pending.clock = () -> 100L;
    Pending.recent("rec", "Waterloo 200", "Waterloo 200: g1", g1);
    Pending.clock = () -> 200L;
    Pending.recent("rec", "Waterloo 200", "Waterloo 200: g2", g2);
    Pending.recent("rec", "Waterloo 200", "Waterloo 200: gone", tmp.resolve("gone.vsav"));
    Pending.clock = System::currentTimeMillis;
    expect("recent games", new Collector(pf).recent(8), "[Waterloo 200: g2, Waterloo 200: g1]");
    Pending.remove("rec");

    // the player's own watched folders: files changed after the folder was added; opened ones drop out until changed
    final Path mine = Files.createDirectories(tmp.resolve("mine"));
    final Path before = Files.write(mine.resolve("old.vsav"), new byte[1]);
    final Path after = Files.write(mine.resolve("new.vlog"), new byte[1]);
    Files.write(mine.resolve("readme.txt"), new byte[1]);
    Files.setLastModifiedTime(before, FileTime.fromMillis(t0 - 5000));
    Files.setLastModifiedTime(after, FileTime.fromMillis(t0 + 5000));
    st.addFolder(mine.toString(), t0);
    expect("own watched folder: nothing new yet", new Collector(pf).collect(t0, false, st), "[]");
    final Path arrived = Files.write(mine.resolve("arrived.vsav"), new byte[1]);
    Files.setLastModifiedTime(arrived, FileTime.fromMillis(t0 - 60_000));   // synced late, with the sender's old time
    expect("a file arriving later counts, whatever its date", new Collector(pf).collect(t0, false, st), "[folder/arrived.vsav]");
    Files.delete(arrived);
    st.opened.remove(after.toString());
    expect("own watched folder: the new move file", new Collector(pf).collect(t0, false, st), "[folder/new.vlog]");
    st.opened.put(after.toString(), t0 + 5000);
    expect("opened from the menu: dealt with", new Collector(pf).collect(t0, false, st), "[]");
    Files.setLastModifiedTime(after, FileTime.fromMillis(t0 + 9000));
    expect("changed again: back", new Collector(pf).collect(t0, false, st), "[folder/new.vlog]");
    st.save();
    final Settings st2 = new Settings(pf).load();
    expect("settings saved and read", st2.folders.keySet() + " " + st2.notify + " " + st2.checkUpdates, "[" + mine + "] true true");
    st.folders.clear();
    st.opened.clear();
    st.save();

    // review fixes (Fable, 9 Dec 2026)
    final StringBuilder deep = new StringBuilder();
    for (int k = 0; k < 100000; k++) deep.append('[');
    threw = false;
    try { Json.parse(deep.toString()); } catch (IllegalArgumentException x) { threw = x.getMessage().contains("deep"); }
    expect("deep JSON refused, no stack overflow", threw, true);
    Files.write(Pending.file("deep"), deep.toString().getBytes());
    final Collector dc = new Collector(pf);
    dc.collect(t0, false);
    expect("a deep file is one source's problem", dc.problems.containsKey("deep"), true);
    Pending.remove("deep");
    final Path save = Files.write(tmp.resolve("ok.vsav"), new byte[1]);
    final Path exe = Files.write(tmp.resolve("evil.command"), new byte[1]);
    final Path vmod = Files.write(tmp.resolve("x.vmod"), new byte[1]);
    expect("opens: a save", Helper.safeToOpen(save.toString()), true);
    expect("opens: an https page", Helper.safeToOpen("https://github.com/vassalengine/vassal/releases/tag/3.8.5"), true);
    for (String bad : Arrays.asList(exe.toString(), vmod.toString(), "file:///etc/passwd", "smb://host/x.vsav",
      "\\\\host\\share\\x.vsav", "//host/share/x.vsav", "javascript:alert(1)", "http://example.com/x",
      "https://user@evil.com/", "ms-msdt:foo", "relative.vsav", tmp.resolve("missing.vsav").toString())) {
      expect("never opens " + bad, Helper.safeToOpen(bad), false);
    }
    if (!Install.os().equals("win")) {
      final Path link = tmp.resolve("link.vsav");
      Files.createSymbolicLink(link, exe);
      expect("never opens a link", Helper.safeToOpen(link.toString()), false);
    }
    for (String bad : Arrays.asList("http://localhost.evil.com/", "http://127.0.0.1.evil.com/", "http://localhost@evil.com/",
      "http://example.com/", "ftp://x/", "https://u:p@x.com/")) {
      expect("never asks " + bad, Collector.askable(bad), false);
    }
    expect("asks https and this computer", Collector.askable("https://ccn.example/w") && Collector.askable("http://localhost:8080/w"), true);
    expect("Windows .reg value escaped", Install.regFile("\"C:\\J\\javaw.exe\" \"-jar\"").contains(
      "\"Vassal pending moves\"=\"\\\"C:\\\\J\\\\javaw.exe\\\" \\\"-jar\\\"\""), true);
    expect("Linux Exec argument escaped", Install.execArg("/a b/$x`\"%"), "\"/a b/\\\\$x\\\\`\\\\\"%%\"");
    expect("Linux Exec backslash: four", Install.execArg("a\\b"), "\"a\\\\\\\\b\"");
    for (String unc : Arrays.asList("/\\host\\share\\x.vsav", "\\/host/share/x.vsav", "//h/s/x.vsav", "\\\\h\\s\\x.vsav")) {
      expect("network path " + unc, Helper.networkPath(unc) && !Helper.safeToOpen(unc), true);
    }
    expect("a local path is not a network path", Helper.networkPath(save.toString()), false);
    final Settings dw = new Settings(pf);
    dw.opened.put("/x.vsav", 1000L);
    expect("dealt with: same time only", dw.dealtWith("/x.vsav", 1000L) + " " + dw.dealtWith("/x.vsav", 900L) + " " + dw.dealtWith("/x.vsav", 1100L), "true false false");
    final Settings off = new Settings(pf).load();
    off.startAtLogin = false;
    off.save();
    expect("player's start at login off: a module does not undo it", Install.ensure(false).contains("turned off by the player"), true);
    off.startAtLogin = true;
    off.save();
    expect("recent games: saves and logs only", Pending.recent("r2", "X", "x", vmod), false);
    Pending.remove("r2");
    expect("update page built from repository and tag", ups.get(1).page,
      "https://github.com/RiverWanderer-Vassal/vassal-module-issues/releases/tag/hereistand-v0.3.44");
    // two writers at once lose nothing
    final Thread[] ws = new Thread[8];
    for (int k = 0; k < ws.length; k++) {
      final int kk = k;
      ws[k] = new Thread(() -> Pending.recent("race", "R", "g" + kk, tmp.resolve("g" + kk + ".vsav")));
      ws[k].start();
    }
    for (Thread w : ws) w.join();
    expect("concurrent writers: all kept", Json.list(Pending.read("race"), "recent").size(), 8);
    Pending.remove("race");

    // installed copies of Vassal, newest first
    final Path apps = tmp.resolve("Applications");
    for (String[] a : new String[][] {{"VASSAL.app", "3.8.4"}, {"VASSAL 3.7.30.app", "3.7.30"}, {"VASSAL BigMac.app", "3.8.4"}, {"Vassal 2.app", "3.10.1"}}) {
      final Path c = Files.createDirectories(apps.resolve(a[0]).resolve("Contents"));
      Files.write(c.resolve("Info.plist"), ("<plist><dict><key>CFBundleShortVersionString</key>\n  <string>" + a[1] + "</string></dict></plist>").getBytes());
    }
    Files.createDirectories(apps.resolve("Notes.app").resolve("Contents"));
    expect("Mac copies, newest first", Installs.find(Arrays.asList(apps), "mac"),
      "[Vassal 3.10.1 (Vassal 2), Vassal 3.8.4, Vassal 3.8.4 (Vassal BigMac) [dev], Vassal 3.7.30]");
    // development builds apart from releases; updates measured against the newest release installed
    expect("dev builds", Arrays.asList(Installs.dev("3.8.2", "VASSAL", null), Installs.dev("3.8.2", "VASSAL 3.8.2", null),
      Installs.dev("3.7.12", "VASSAL-3.7.12", null), Installs.dev("3.8.4-SNAPSHOT", "VASSAL", null), Installs.dev("3.8.4-12-gabc1234", "VASSAL", null),
      Installs.dev("3.8.4", "VASSAL BigMac", null), Installs.dev("3.9.0-beta2", "VASSAL 3.9.0-beta2", null),
      Installs.dev("3.8.3", "VASSAL 2", true), Installs.dev("3.8.4", "VASSAL", false), Installs.dev("3.8.4", "VASSAL BigMac", false)),
      "[false, false, false, true, true, true, true, true, false, false]");
    expect("update measured against the newest release", Helper.installedRelease(Installs.find(Arrays.asList(apps), "mac")), "3.10.1");
    final Path shiny = Files.createDirectories(tmp.resolve("ShinyApps"));
    for (String[] a : new String[][] {{"VASSAL.app", "3.8.2", "Resources/Java", "lib/vassal-deprecation-3.8.2.jar"},
      {"VASSAL Notes Issue.app", "3.8.5", "app", "lib/vassal-deprecation-3.8.5-SNAPSHOT.jar"}}) {
      final Path c = Files.createDirectories(shiny.resolve(a[0]).resolve("Contents"));
      Files.write(c.resolve("Info.plist"), ("<key>CFBundleShortVersionString</key><string>" + a[1] + "</string>").getBytes());
      final java.util.jar.Manifest mf = new java.util.jar.Manifest();
      mf.getMainAttributes().put(java.util.jar.Attributes.Name.MANIFEST_VERSION, "1.0");
      mf.getMainAttributes().put(java.util.jar.Attributes.Name.CLASS_PATH, a[3]);
      final Path jar = Files.createDirectories(c.resolve(a[2])).resolve("Vengine.jar");
      try (java.util.jar.JarOutputStream jo = new java.util.jar.JarOutputStream(Files.newOutputStream(jar), mf)) { }
    }
    final List<Installs.Copy> sh = Installs.find(Arrays.asList(shiny), "mac");
    expect("a dev build is listed but not the default", sh + " " + Installs.newestRelease(sh), "[Vassal 3.8.5 (Vassal Notes Issue) [dev], Vassal 3.8.2] Vassal 3.8.2");
    expect("a dev build hides no update", Helper.installedRelease(sh), "3.8.2");
    final String notes = shiny.resolve("VASSAL Notes Issue.app").toString();
    Installs.markRunning(sh, Arrays.asList(new String[][] {{notes + "/Contents/MacOS/VASSAL", notes + "/Contents/MacOS/VASSAL"}}));
    expect("a jpackage app's launcher is its Module Manager", sh, "[Vassal 3.8.5 (Vassal Notes Issue) [dev] (running), Vassal 3.8.2]");
    final Path progFiles = tmp.resolve("Program Files");
    Files.createDirectories(progFiles.resolve("VASSAL-3.7.12"));
    Files.write(progFiles.resolve("VASSAL-3.7.12").resolve("VASSAL.exe"), new byte[1]);
    Files.createDirectories(progFiles.resolve("VASSAL-3.8.4"));
    Files.write(progFiles.resolve("VASSAL-3.8.4").resolve("VASSAL.exe"), new byte[1]);
    Files.createDirectories(progFiles.resolve("VASSAL-3.6.0"));   // uninstalled: no VASSAL.exe
    expect("Windows copies", Installs.find(Arrays.asList(progFiles), "win"), "[Vassal 3.8.4, Vassal 3.7.12]");

    // Linux: tarballs in home and /opt, the distribution packages' /usr/share/vassal (its version from Vengine.jar), Flatpak
    final Path usrShare = tmp.resolve("usr-share");
    Files.createDirectories(usrShare.resolve("vassal").resolve("lib"));
    Files.write(usrShare.resolve("vassal").resolve("VASSAL.sh"), new byte[1]);
    writeEngine(usrShare.resolve("vassal").resolve("lib").resolve("Vengine.jar"), "3.8.3");
    Files.createDirectories(usrShare.resolve("VASSAL-3.8.4"));
    Files.write(usrShare.resolve("VASSAL-3.8.4").resolve("VASSAL.sh"), new byte[1]);
    expect("Linux copies: a package's version from its Vengine.jar", Installs.find(Arrays.asList(usrShare), "other"), "[Vassal 3.8.4, Vassal 3.8.3]");
    final Path fpBase = tmp.resolve("flatpak-app");
    final Path fpFiles = Files.createDirectories(fpBase.resolve(Installs.FLATPAK_ID).resolve("current").resolve("active").resolve("files").resolve("lib")).getParent();
    Files.write(fpFiles.resolve("VASSAL.sh"), new byte[1]);
    writeEngine(fpFiles.resolve("lib").resolve("Vengine.jar"), "3.8.4");
    final Installs.Copy fp = Installs.flatpak(fpBase);
    expect("a Flatpak copy is found, with its version", fp == null ? null : fp.label() + " " + fp.flatpak, "Vassal 3.8.4 (Flatpak) " + Installs.FLATPAK_ID);
    expect("no Flatpak, none", Installs.flatpak(tmp.resolve("no-flatpak")), null);
    final List<Installs.Copy> fps = new ArrayList<>(Arrays.asList(fp));
    Installs.markRunning(fps, Arrays.<String[]>asList(new String[] {"/app/jre/bin/java",
      "/app/jre/bin/java -cp /app/lib/Vengine.jar VASSAL.launch.ModuleManager", "4242"}), "other");
    expect("a Flatpak's Module Manager is seen running (its processes see /app)", fp.running + " " + fp.managers, "true [4242]");
    expect("from a Flatpak, the helper starts at login through flatpak run",
      String.join(" ", Install.flatpakCommand(Path.of("/home/p/.local/share/Vassal Modules/pending-helper/h.jar"))),
      "/usr/bin/flatpak run --command=java " + Installs.FLATPAK_ID + " -Xmx64m -jar /home/p/.local/share/Vassal Modules/pending-helper/h.jar");

    // a copy whose Module Manager runs is marked (the helper greys out its Open item)
    final List<Installs.Copy> macs = Installs.find(Arrays.asList(apps), "mac");
    final String a384 = apps.resolve("VASSAL.app").toString();
    Installs.markRunning(macs, Arrays.asList(
      new String[] {a384 + "/Contents/MacOS/jre/bin/java", a384 + "/Contents/MacOS/jre/bin/java -classpath " + a384 + "/Contents/Resources/Java/Vengine.jar VASSAL.launch.ModuleManager"},
      new String[] {"/usr/bin/java", "/usr/bin/java -cp " + apps.resolve("VASSAL BigMac.app") + "/x.jar VASSAL.launch.Player"},
      new String[] {"/bin/zsh", "/bin/zsh"}));
    // as macOS reports them (iMac, 9 Dec 2026): a relative program, the app only in -Duser.dir; the helper itself runs
    // the app's Java too, and must not count
    final List<Installs.Copy> macs2 = Installs.find(Arrays.asList(apps), "mac");
    final String a3730 = apps.resolve("VASSAL 3.7.30.app").toString();
    Installs.markRunning(macs2, Arrays.asList(
      new String[] {"Contents/MacOS/jre/bin/java", "Contents/MacOS/jre/bin/java -Duser.home=/Users/x -Duser.dir=" + a3730
        + "/Contents/MacOS/../.. -Xdock:name=VASSAL -classpath Contents/Resources/Java/Vengine.jar VASSAL.launch.ModuleManager"},
      new String[] {"/bin/bash", "/bin/bash " + a3730 + "/Contents/MacOS/VASSAL.sh"},
      new String[] {a384 + "/Contents/MacOS/jre/bin/java", a384 + "/Contents/MacOS/jre/bin/java -Xmx64m -jar /x/vassal-pending-helper.jar"}));
    expect("its Module Manager's process is kept for Quit", macs2.get(3).managers.size() + " " + macs2.get(3).playing, "0 false");
    expect("running Module Manager as macOS reports it", macs2,
      "[Vassal 3.10.1 (Vassal 2), Vassal 3.8.4, Vassal 3.8.4 (Vassal BigMac) [dev], Vassal 3.7.30 (running)]");
    expect("running Module Manager marked", macs, "[Vassal 3.10.1 (Vassal 2), Vassal 3.8.4 (running), Vassal 3.8.4 (Vassal BigMac) [dev], Vassal 3.7.30]");
    final List<Installs.Copy> wins = Installs.find(Arrays.asList(progFiles), "win");
    final String w384 = progFiles.resolve("VASSAL-3.8.4").toString();
    Installs.markRunning(wins, Arrays.asList(new String[] {w384 + java.io.File.separator + "jre" + java.io.File.separator + "bin" + java.io.File.separator + "javaw.exe", ""},
      new String[] {progFiles.resolve("VASSAL-3.7.12").resolve("uninst.exe").toString(), ""}), "win");
    expect("running copy without a command line", wins, "[Vassal 3.8.4 (running), Vassal 3.7.12]");
    // the helper itself runs a Vassal's Java: never a running Vassal (Mark, 11 Dec 2026: "(running)" with Vassal closed)
    final List<Installs.Copy> macs3 = Installs.find(Arrays.asList(apps), "mac");
    Installs.markRunning(macs3, Arrays.asList(
      new String[] {a384 + "/Contents/MacOS/jre/bin/java", ""},
      new String[] {a384 + "/Contents/MacOS/jre/bin/java", a384 + "/Contents/MacOS/jre/bin/java -Xmx64m -jar /x/vassal-pending-helper-0.12.4.jar VASSAL.launch.ModuleManager"}), "mac");
    expect("the helper and hidden command lines are not a running Vassal on a Mac", macs3.toString().contains("running"), false);
    expect("Vassal, not VASSAL, in a copy's name", macs3.get(2).label(), "Vassal 3.8.4 (Vassal BigMac)");
    // a Module Manager's process id is kept so the menu can quit it; an open game of the same copy holds that back
    final List<Installs.Copy> macs4 = Installs.find(Arrays.asList(apps), "mac");
    Installs.markRunning(macs4, Arrays.asList(
      new String[] {"Contents/MacOS/jre/bin/java", "java -Duser.dir=" + a384 + "/Contents/MacOS/../.. -classpath Contents/Resources/Java/Vengine.jar VASSAL.launch.ModuleManager", "31374"},
      new String[] {"/x/dock/Here I Stand/Here I Stand", "x -Duser.dir=" + a384 + "/Contents/MacOS/../.. -cp Contents/Resources/Java/Vengine.jar VASSAL.launch.Player --load -- /x/HereIStand.vmod", "40376"}), "mac");
    final Installs.Copy v384 = macs4.get(1);
    expect("Module Manager kept for Quit, game open", v384.running + " " + v384.managers + " " + v384.playing, "true [31374] true");
    // hidden or shown: lsappinfo as macOS 26 prints it (iMac, 11 Dec 2026)
    final String lsList = "  1) \"VASSAL\" ASN:0x0-0x3d36d33: \n    bundleID=\"net.java.openjdk.java\"\n    pid = 31374 type=\"Foreground\" flavor=3\n"
      + "  2) \"Vassal pending moves\" ASN:0x0-0x3ffdffa: \n    pid = 86948 type=\"UIElement\" flavor=3\n";
    Installs.markHidden(macs4, lsList, "[ ASN:0x0-0x3d36d33-\"VASSAL\": ]");
    expect("a Module Manager in the Dock and shown is not hidden", v384.hidden, false);
    Installs.markHidden(macs4, lsList, "[ ASN:0x0-0x1-\"Finder\": ]");
    expect("one not in the visible list is hidden", v384.hidden, true);
    expect("bring to front: its Module Manager in the Dock", v384.frontPid, 31374L);
    expect("bring to front asks AppKit for that process", String.join(" ", Installs.frontCommand(31374)).contains(
      "runningApplicationWithProcessIdentifier(31374)"), true);
    Installs.markHidden(macs4, "  1) \"Finder\" ASN:0x0-0x1: \n    pid = 5 type=\"Foreground\"\n", "[ ASN:0x0-0x1-\"Finder\": ]");
    expect("one the Dock doesn't know is hidden", v384 + "", "Vassal 3.8.4 (running, no window)");
    expect("nothing in the Dock: nothing to bring to the front", v384.frontPid, 0L);
    v384.games.add(40376L);
    Installs.markHidden(macs4, "  1) \"Here I Stand\" ASN:0x0-0x9: \n    pid = 40376 type=\"Foreground\"\n",
      "[ ASN:0x0-0x9-\"Here I Stand\": ]");
    expect("a game in the Dock is brought forward when its Module Manager is not", v384.frontPid, 40376L);
    v384.games.clear();
    v384.hidden = false;
    Installs.markHidden(macs4, "", "");
    expect("unknown marks nothing", v384.hidden, false);
    // a stranded Module Manager (no Dock app, no game) is closed after a minute and three looks; never with a game open
    final List<Long> quitPids = new ArrayList<>();
    Helper.quitter = c -> { quitPids.addAll(c.managers); return c.managers.size(); };
    final List<Installs.Copy> st1 = Installs.find(Arrays.asList(apps), "mac");
    Installs.markRunning(st1, Arrays.<String[]>asList(new String[] {"Contents/MacOS/jre/bin/java",
      "java -Duser.dir=" + a384 + "/Contents/MacOS/../.. -classpath Contents/Resources/Java/Vengine.jar VASSAL.launch.ModuleManager", "777"}), "mac");
    Installs.markHidden(st1, "  1) \"Finder\" ASN:0x0-0x1: \n    pid = 5 type=\"Foreground\"\n", "[ ASN:0x0-0x1-\"Finder\": ]");
    expect("stranded: no Dock app", st1.get(1).noDock + " " + st1.get(1).hidden, "true true");
    Helper.closeStranded(st1, 0);
    Helper.closeStranded(st1, 30_000);
    expect("not closed before a minute", quitPids, "[]");
    Helper.closeStranded(st1, 61_000);
    expect("closed after a minute and three looks", quitPids, "[777]");
    quitPids.clear();
    st1.get(1).playing = true;
    st1.get(1).games.add(888L);
    st1.get(1).gamesNoDock = false;
    for (long t = 0; t <= 300_000; t += 20_000) Helper.closeStranded(st1, 100_000_000L + t);
    expect("never with a game the player can see", quitPids, "[]");
    st1.get(1).gamesNoDock = true;
    for (long t = 0; t <= 80_000; t += 20_000) Helper.closeStranded(st1, 150_000_000L + t);
    expect("a game restored with nothing to see is closed with it", quitPids, "[777, 888]");
    quitPids.clear();
    st1.get(1).playing = false;
    st1.get(1).games.clear();
    Installs.markHidden(st1, lsList.replace("31374", "777"), "[ ASN:0x1-0x1-\"Finder\": ]");
    expect("hidden with Command-H: in the Dock, not stranded", st1.get(1).noDock + " " + st1.get(1).hidden, "false true");
    for (long t = 0; t <= 300_000; t += 20_000) Helper.closeStranded(st1, 200_000_000L + t);
    expect("never one in the Dock", quitPids, "[]");
    Helper.quitter = Installs::quit;

    // the helper's bits
    expect("versions by number", Install.compare("0.10.0", "0.9.9") > 0, true);
    expect("versions equal", Install.compare("0.2", "0.2.0"), 0);
    expect("age", Arrays.asList(Helper.age(30_000), Helper.age(300_000), Helper.age(3 * 3600_000L), Helper.age(86400_000L), Helper.age(3 * 86400_000L)),
      "[now, 5 min, 3 h, 1 day, 3 days]");
    expect("menu bar picture at 2x", Helper.draw(7, 2).getWidth(), 44);
    expect("Vassal Plus icon readable", Icon.vassalPlus(1) != null && Icon.vassalPlus(2) != null, true);
    expect("icon sizes", Icon.vassalPlus(1).getWidth() + "/" + Icon.vassalPlus(2).getWidth(), "22/44");
    final java.awt.image.BufferedImage waiting = Helper.draw(2, 2), none = Helper.draw(0, 2);
    expect("games waiting: red pill top right", Integer.toHexString(waiting.getRGB(25, 11)).startsWith("ffd6"), true);
    int white = 0;
    for (int x = 22; x < 44; x++) for (int y = 1; y < 22; y++) if (waiting.getRGB(x, y) == 0xffffffff) white++;
    expect("a white number on the pill", white > 20, true);
    expect("none waiting: no pill", !Integer.toHexString(none.getRGB(25, 11)).startsWith("ffd6"), true);
    expect("updates only: '!'", Helper.pillText(0, true), "!");
    expect("games and updates: the count", Helper.pillText(3, true), "3");
    expect("nothing: no pill", Helper.pillText(0, false), null);
    expect("updates only: a red pill", Integer.toHexString(Helper.draw(0, true, 2).getRGB(25, 11)).startsWith("ffd6"), true);
    expect("wide counts widen the picture", Helper.draw(1, 1).getWidth() + "/" + Helper.draw(12, 1).getWidth() + "/" + Helper.draw(120, 1).getWidth(), "22/25/29");
    expect("the logo is drawn", (waiting.getRGB(22, 30) >>> 24) > 0, true);
    // Windows and Linux: a square mark at the tray's size, the count on a pill over its top right
    expect("square tray marks at the tray's size", Helper.drawSquare(3, false, 16).getWidth() + "x" + Helper.drawSquare(3, false, 16).getHeight()
      + " " + Helper.drawSquare(120, false, 24).getWidth() + "x" + Helper.drawSquare(120, false, 24).getHeight(), "16x16 24x24");
    expect("a square mark shows one digit or 9+", Arrays.asList(Helper.squarePillText(3, false), Helper.squarePillText(12, false),
      Helper.squarePillText(0, true), Helper.squarePillText(0, false)), Arrays.asList("3", "9+", "!", null));
    final java.awt.image.BufferedImage sq = Helper.drawSquare(2, false, 32);
    expect("square mark: red pill top right", Integer.toHexString(sq.getRGB(28, 6)).startsWith("ffd6"), true);
    expect("square mark with none waiting: no pill", !Integer.toHexString(Helper.drawSquare(0, false, 32).getRGB(28, 6)).startsWith("ffd6"), true);
    Helper.traySize = 0;
    expect("on a Mac the menu bar picture as before", Helper.trayImage(2, false).getWidth(null), 22);
    Helper.traySize = 16;
    expect("elsewhere square at the tray's size", Helper.trayImage(2, false).getWidth(null) + "x" + Helper.trayImage(2, false).getHeight(null), "16x16");
    Helper.traySize = 0;

    // the jar a module installs: every class of the package, and they load from it alone
    if (args.length > 0) {
      // the build's out folder (classes in out/classes) or the classes folder itself
      final Path base = Files.isDirectory(Path.of(args[0], "classes")) ? Path.of(args[0], "classes") : Path.of(args[0]);
      final Path classes = base.resolve("vbase").resolve("pending");
      final TreeSet<String> compiled;
      try (Stream<Path> s = Files.list(classes)) {
        compiled = s.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".class"))
          .map(n -> n.replaceFirst("\\.class$", "")).collect(Collectors.toCollection(TreeSet::new));
      }
      expect("Install.CLASSES is the whole package", new TreeSet<>(Install.CLASSES), compiled);
    }
    final Path jar = tmp.resolve("h").resolve(Install.JAR);
    Install.writeJar(jar);
    expect("jar version", Install.installedVersion(jar), Helper.VERSION);
    try (JarFile j = new JarFile(jar.toFile())) {
      expect("jar main class", j.getManifest().getMainAttributes().getValue("Main-Class"), "vbase.pending.Helper");
    }
    try (URLClassLoader cl = new URLClassLoader(new URL[] {jar.toUri().toURL()}, ClassLoader.getPlatformClassLoader())) {
      final List<String> loaded = new ArrayList<>();
      for (String c : Install.CLASSES) loaded.add(Class.forName("vbase.pending." + c, true, cl).getSimpleName());
      expect("every class loads from the jar alone (no Vassal)", loaded.size(), Install.CLASSES.size());
    }
    final List<String> cmd = Install.command("/j/bin/java", jar);
    expect("helper command runs the jar", cmd.subList(cmd.size() - 2, cmd.size()), Arrays.asList("-jar", jar.toString()));
    expect("under test: installs, never starts", Install.ensure(true).contains("started"), false);
    final Path cj = Install.currentJar();
    expect("installed in the test folder, not the player's", cj != null && cj.startsWith(tmp.resolve("appdata")), true);
    expect("a jar per version", cj.getFileName(), "vassal-pending-helper-" + Helper.VERSION + ".jar");
    expect("the same version is left alone (no ping-pong between modules)", Install.ensure(false).contains("already installed"), true);
    Install.ensure(false, true);
    expect("by hand: the same version replaced, under a new name", !Install.currentJar().equals(cj), true);
    try (Stream<Path> jl = Files.list(Install.dir())) {
      expect("old jars removed", jl.filter(p -> p.toString().endsWith(".jar")).count(), 1L);
    }

    // the helper's Java: java.home's, never the process's command (a module-named Dock link on a Mac)
    final Path jh = Path.of(System.getProperty("java.home"), "bin");
    expect("helper's Java from java.home", Install.javaCommand(),
      Install.os().equals("win") ? (Files.isRegularFile(jh.resolve("javaw.exe")) ? jh.resolve("javaw.exe") : jh.resolve("java.exe")) : jh.resolve("java"));
    // the start at login follows Vassal's Java when it moves (a new versioned Vassal app)
    for (String os : Arrays.asList("mac", "other")) {
      final Path f = os.equals("mac") ? Install.macPlist() : Install.linuxAutostart();
      Files.deleteIfExists(f);
      expect(os + ": start at login written", Install.autostart("/A/VASSAL-3.8.4.app/jre/bin/java", jar, os).contains("written"), true);
      expect(os + ": unchanged, not rewritten", Install.autostart("/A/VASSAL-3.8.4.app/jre/bin/java", jar, os).contains("written"), false);
      expect(os + ": Vassal's Java moved, rewritten", Install.autostart("/A/VASSAL-3.8.5.app/jre/bin/java", jar, os).contains("written"), true);
      final String text = new String(Files.readAllBytes(f));
      expect(os + ": names the new Java only", text.contains("3.8.5") && !text.contains("3.8.4"), true);
    }
    expect("mac: menu bar only", Install.command("/j", jar, "mac").contains("-Dapple.awt.UIElement=true"), true);
    Install.uninstall();
    expect("uninstall removes the start at login", Files.exists(Install.macPlist()) || Files.exists(Install.linuxAutostart()), false);

    // a server's headers may hold a token: the source files are the player's alone
    Pending.server("tok", "Tok", "https://example.invalid/w", 300, Map.of("Authorization", "Bearer x"));
    if (Files.getFileStore(Pending.file("tok")).supportsFileAttributeView("posix")) {
      expect("source file owner-only", java.nio.file.attribute.PosixFilePermissions.toString(Files.getPosixFilePermissions(Pending.file("tok"))), "rw-------");
    }

    deleteAll(tmp.toFile());
    System.out.println(fails == 0 ? "ALL OK" : fails + " FAILED");
    if (fails > 0) System.exit(1);
  }

  private static void deleteAll(File f) {
    final File[] k = f.listFiles();
    if (k != null) for (File c : k) deleteAll(c);
    f.delete();
  }
}
