package vbase.discord;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * The Discord status transport (ported with its tests from riverwanderer/vassal, branch discord-rich-presence,
 * VASSAL.tools.discord): the JSON Discord is sent, and DiscordPresence against a fake Discord socket (handshake,
 * unchanged status not resent, rate limit, clear, silent retry, reconnect, error reply). Needs no Discord; the socket
 * cases need Java 16 or later and are skipped before it. Prints ALL OK.
 */
public class DiscordTest {
  static int bad, ran;
  static void check(boolean ok, String what) { if (!ok) { System.out.println("FAIL " + what); bad++; } }

  private static final String APP = "1234";
  private static DiscordPresence presence;
  private static FakeDiscord discord;
  private static Path dir;

  interface Case { void run() throws Exception; }

  static void run(String name, Case c) {
    ran++;
    try {
      dir = Files.createTempDirectory("discord");
      c.run();
    }
    catch (Exception | AssertionError e) {
      System.out.println("FAIL " + name + ": " + e);
      bad++;
    }
    finally {
      if (presence != null) presence.stop();
      presence = null;
      try { if (discord != null) discord.close(); } catch (Exception ignored) { }
      discord = null;
      try { Files.deleteIfExists(dir); } catch (Exception ignored) { }
    }
  }

  private static DiscordActivity activity(String details) {
    return DiscordActivity.builder().details(details).state("Solo").build();
  }

  private static DiscordPresence start(DiscordPipe.Opener opener, long minInterval, long retry) {
    presence = new DiscordPresence(APP, opener, minInterval, retry, retry * 2, 2_000, System::currentTimeMillis);
    return presence;
  }

  public static void main(String[] a) throws Exception {
    // DiscordActivity and Json
    DiscordActivity act = DiscordActivity.builder()
      .details("Example Game · Waterloo")
      .state("Online · 2 players")
      .startTimestamp(1700000000L)
      .largeImage("https://example.com/box.png", "Example Game 3.0")
      .smallImage("vassal", "Vassal 3.9.0")
      .button("Get the module", "https://vassalengine.org/library/projects/ccn")
      .build();
    check(("{\"details\":\"Example Game · Waterloo\",\"state\":\"Online · 2 players\"," +
      "\"timestamps\":{\"start\":1700000000}," +
      "\"assets\":{\"large_image\":\"https://example.com/box.png\",\"large_text\":\"Example Game 3.0\"," +
      "\"small_image\":\"vassal\",\"small_text\":\"Vassal 3.9.0\"}," +
      "\"buttons\":[{\"label\":\"Get the module\",\"url\":\"https://vassalengine.org/library/projects/ccn\"}]}")
      .equals(act.toJson()), "Discord JSON: " + act.toJson());
    check("{\"details\":\"A \\\"quoted\\\" \\\\ name\"}".equals(DiscordActivity.builder().details("A \"quoted\" \\ name").build().toJson()), "quotes and backslashes escaped");
    DiscordActivity cut = DiscordActivity.builder().details("x").state("y".repeat(200)).build();
    check(cut.getDetails() == null, "one-letter text dropped");
    check(cut.getState().length() == DiscordActivity.MAX_TEXT && cut.getState().endsWith("…"), "long text cut to 128 by Discord's rule");
    DiscordActivity buttons = DiscordActivity.builder()
      .button("", "https://a.example")
      .button("Not a web address", "file:///etc/passwd")
      .button("This label is far too long for Discord", "https://b.example")
      .button("One", "https://one.example")
      .button("Two", "http://two.example")
      .button("Three", "https://three.example")
      .build();
    check(buttons.getButtons().size() == 2 && "One".equals(buttons.getButtons().get(0).getLabel()) && "Two".equals(buttons.getButtons().get(1).getLabel()), "only two good buttons kept");
    DiscordActivity same = DiscordActivity.builder().details("Same").state("Solo").build();
    check(same.equals(same.toBuilder().build()) && !same.equals(same.toBuilder().state("Online").build()), "equal activities are equal");
    check("READY".equals(Json.stringValue("{\"cmd\":\"DISPATCH\", \"evt\" : \"READY\"}", "evt")) && Json.stringValue("{\"evt\":null}", "evt") == null, "Json reads string values");

    run("no Discord fails silently and retries", () -> {
      AtomicInteger attempts = new AtomicInteger();
      start(() -> { attempts.incrementAndGet(); return null; }, 0, 300);
      presence.set(activity("Nobody listening"));
      Thread.sleep(1_100);
      int n = attempts.get();
      check(n >= 2 && n <= 5, "attempts: " + n);
    });

    if (!FakeDiscord.unixSocketsWork()) {
      System.out.println("(socket cases skipped: Java " + System.getProperty("java.version") + " has no Unix sockets)");
    }
    else {
      run("handshake then activity", () -> {
        discord = new FakeDiscord(dir);
        start(discord.opener(), 0, 1_000).set(activity("CCN · Waterloo"));
        String sent = discord.next(2_000);
        check(sent != null && sent.contains("\"details\":\"CCN · Waterloo\""), "activity sent: " + sent);
        check(discord.handshakes.size() == 1 && discord.handshakes.get(0).contains("\"client_id\":\"1234\""), "one handshake with the app id");
      });
      run("unchanged status not resent", () -> {
        discord = new FakeDiscord(dir);
        start(discord.opener(), 0, 1_000);
        presence.set(activity("Same"));
        check(discord.next(2_000) != null, "first sent");
        presence.set(activity("Same"));
        check(discord.next(300) == null, "the same again is not sent");
      });
      run("reassert resends", () -> {
        discord = new FakeDiscord(dir);
        start(discord.opener(), 0, 1_000);
        presence.set(activity("Same"));
        check(discord.next(2_000) != null, "first sent");
        presence.reassert(activity("Same"));
        check(discord.next(2_000) != null, "reassert sends the same again");
      });
      run("rate limit sends only the newest", () -> {
        discord = new FakeDiscord(dir);
        start(discord.opener(), 700, 1_000);
        presence.set(activity("First"));
        String first = discord.next(2_000);
        check(first != null && first.contains("First"), "first sent");
        long t0 = System.currentTimeMillis();
        presence.set(activity("Second"));
        presence.set(activity("Third"));
        String sent = discord.next(3_000);
        check(sent != null && sent.contains("Third"), "newest sent: " + sent);
        check(System.currentTimeMillis() - t0 >= 500, "not sent too soon");
        check(discord.next(1_000) == null, "the older one never sent");
      });
      run("clear sends a null activity", () -> {
        discord = new FakeDiscord(dir);
        start(discord.opener(), 0, 1_000);
        presence.set(activity("Playing"));
        check(discord.next(2_000) != null, "first sent");
        presence.clear();
        check("null".equals(discord.next(2_000)), "cleared");
      });
      run("connects when Discord starts later", () -> {
        AtomicLong open = new AtomicLong();
        start(() -> open.get() == 0 ? null : discord.opener().open(), 0, 300);
        presence.set(activity("Waiting"));
        Thread.sleep(400);
        discord = new FakeDiscord(dir);
        open.set(1);
        String sent = discord.next(3_000);
        check(sent != null && sent.contains("Waiting"), "sent once Discord is there");
      });
      run("reconnects after a drop", () -> {
        discord = new FakeDiscord(dir);
        start(discord.opener(), 0, 300);
        presence.set(activity("One"));
        check(discord.next(2_000) != null, "first sent");
        discord.dropClients();
        Thread.sleep(200);
        presence.set(activity("Two"));
        String sent = discord.next(3_000);
        check(sent != null && sent.contains("Two"), "sent after reconnecting");
        check(discord.connections.get() == 2, "two connections");
      });
      run("error reply retried later", () -> {
        discord = new FakeDiscord(dir);
        discord.refuseActivity = true;
        start(discord.opener(), 0, 300);
        presence.set(activity("Refused"));
        Thread.sleep(200);
        discord.refuseActivity = false;
        String sent = discord.next(3_000);
        check(sent != null && sent.contains("Refused"), "sent on retry");
      });
      run("stop is quiet", () -> {
        discord = new FakeDiscord(dir);
        start(discord.opener(), 0, 1_000);
        presence.stop();
        presence.set(activity("After stop"));
        check(discord.next(500) == null, "nothing after stop");
      });
    }
    System.out.println(bad == 0 ? "ALL OK" : bad + " FAILED");
    System.exit(bad == 0 ? 0 : 1);
  }
}
