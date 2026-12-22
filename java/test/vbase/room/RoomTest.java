// BASE FILE: from RiverWanderer-Vassal/vassal-base at a release tag. Change it there, not in a copy.
package vbase.room;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Turn-based play's parts that need neither Vassal nor the network: frames, the JSON reader and writer, seat ids,
 * this computer's identity and seat tokens, texts. Prints ALL OK.
 * Usage: java -cp "out/classes:out/test:$VASSAL_LIB/*" vbase.room.RoomTest
 */
public final class RoomTest {
  private static int fails = 0;

  private static void expect(String what, Object got, Object want) {
    final boolean ok = String.valueOf(want).equals(String.valueOf(got));
    if (!ok) fails++;
    System.out.println((ok ? "ok   " : "FAIL ") + what + ": " + got + (ok ? "" : "   (want " + want + ")"));
  }

  public static void main(String[] args) throws Exception {
    // frames: a short move in one part, a long one in several, back the same
    final List<String> one = Frames.split(Frames.COMMANDS, "+/123/stack\tpiece moved");
    expect("a short move is one part", one.size(), 1);
    expect("the part says what it is", one.get(0).startsWith("vbr1|C|1|1|"), true);
    final Frames.Assembler a = new Frames.Assembler();
    expect("and comes back whole", a.add(one.get(0)).text(), "+/123/stack\tpiece moved");
    final byte[] big = new byte[200_000];
    new Random(7).nextBytes(big);   // random bytes do not compress: many parts
    final List<String> parts = Frames.split(Frames.START, big);
    expect("a big start is many parts", parts.size() > 20, true);
    boolean fit = true;
    for (String p : parts) fit &= p.length() <= 8000;
    expect("every part fits a room action", fit, true);
    Frames.Payload back = null;
    for (String p : parts) back = a.add(p);
    expect("parts come back as the start", back != null && back.kind == Frames.START && Arrays.equals(back.bytes, big), true);
    final Frames.Assembler b = new Frames.Assembler();
    b.add(parts.get(0));
    String err = null;
    try { b.add(parts.get(2)); } catch (IllegalArgumentException e) { err = e.getMessage(); }
    expect("a missing part is caught", err != null, true);
    expect("not ours", Frames.ours("hello"), false);
    final String unicode = "Les Français à Plancenoit — ⚠";
    expect("text keeps every character", new Frames.Assembler().add(Frames.split(Frames.COMMANDS, unicode).get(0)).text(), unicode);

    // JSON both ways, with free text
    final String js = RoomLink.write(Map.of("action", "a\"b\\c\nd\te"));
    expect("JSON escapes", js, "{\"action\":\"a\\\"b\\\\c\\nd\\te\"}");
    expect("JSON reads it back", RoomLink.obj(js).get("action"), "a\"b\\c\nd\te");
    final Map<?, ?> st = RoomLink.obj("{\"room\":true,\"count\":3,\"seats\":[{\"seat\":\"French\",\"army\":\"French\",\"claimed\":true}],\"awaiting\":{\"seat\":\"British\",\"kind\":\"turn\"}}");
    expect("room count", RoomLink.num(st.get("count")), 3);

    // seat ids
    expect("seat id", TurnBased.seatId("French Army (Grouchy)"), "French_Army_Grouchy_");
    expect("seat id length", TurnBased.seatId("A very long side name indeed, longer").length(), 24);
    expect("seat id never empty", TurnBased.seatId("  "), "Side");

    // identity: made once, kept, owner only; tokens differ per game
    final Path dir = Files.createTempDirectory("vbase-id");
    final Identity i1 = Identity.in(dir), i2 = Identity.in(dir);
    expect("kept between runs", i1.seatToken("g").token, i2.seatToken("g").token);
    expect("a token per game", i1.seatToken("g1").token.equals(i1.seatToken("g2").token), false);
    expect("token hash", i1.seatToken("g").hash.length(), 64);
    try {
      expect("owner only", java.nio.file.attribute.PosixFilePermissions.toString(Files.getPosixFilePermissions(dir.resolve("vbase-identity"))), "rw-------");
    } catch (UnsupportedOperationException e) { expect("owner only (not POSIX)", true, true); }
    expect("notes secret", i1.notesSecret().matches("[0-9a-f]{64}"), true);
    expect("another computer, another identity", Identity.in(Files.createTempDirectory("vbase-id2")).notesSecret().equals(i1.notesSecret()), false);
    expect("the file holds only the root", new String(Files.readAllBytes(dir.resolve("vbase-identity")), StandardCharsets.US_ASCII).trim().length(), 64);

    // texts
    final TurnBased tb = new TurnBased(new TurnBased.Host() {
      public String serviceModule() { return "ExampleGame"; }
      public String awaiting() { return "Red"; }
      public String label() { return "Scenario 1"; }
    });
    expect("English", tb.t("tb.status.waiting", "Red"), "waiting for Red");
    expect("one day", tb.t("tb.timer.days", 1), "1 day");
    expect("three days", tb.t("tb.timer.days", 3), "3 days");
    expect("apostrophes", tb.t("tb.menu.record"), "The game's Fair Play record");

    // "Anyone up for a game?"
    expect("two sides: one other in the room fills it", AskForGame.full(2, 1, 0), true);
    expect("alone in the room: not full", AskForGame.full(2, 0, 1), false);
    expect("five sides: three others don't fill it", AskForGame.full(5, 3, 0), false);
    expect("every seat of a turn-based game taken", AskForGame.full(3, 0, 3), true);
    AskForGame.Status as = AskForGame.Status.of(RoomLink.obj("{\"on\":true,\"linked\":true,\"name\":\"Mark\",\"member\":null,\"join\":\"file:///etc\",\"channelUrl\":\"https://discord.com/channels/1/2\",\"hours\":3}"));
    expect("ask status", as.on + " " + as.linked + " " + as.name + " " + as.hours + " " + as.channelUrl, "true true Mark 3 https://discord.com/channels/1/2");
    expect("Discord not saying is not a no", as.member, true);
    expect("only web addresses are opened", as.join, null);
    expect("not on the server", AskForGame.Status.of(RoomLink.obj("{\"on\":true,\"linked\":true,\"member\":false}")).member, false);
    expect("refusals: too soon", tb.ask.why(new vbase.fair.DiceService.Refused(429, "one ask every 5 minutes")), tb.t("ask.tooSoon"));
    expect("refusals: the day's asks", tb.ask.why(new vbase.fair.DiceService.Refused(429, "that is as many asks as one player may post in a day")), tb.t("ask.tooMany"));
    expect("refusals: banned", tb.ask.why(new vbase.fair.DiceService.Refused(403, "this Discord account is banned")), tb.t("ask.banned"));
    expect("refusals: no network", tb.ask.why(new java.io.IOException("x")), tb.t("ask.failed"));
    expect("hours", tb.t("ask.intro", 2).contains("after 2 hours,") && tb.t("ask.intro", 1).contains("after 1 hour,"), true);
    expect("a name is never HTML", AskForGame.wrap("<b>x").contains("&lt;b&gt;x"), true);

    // the pending-moves badge: without the service's list, only the open game, and only on this player's move
    final java.nio.file.Path pend = Files.createTempDirectory("vbase-pend");
    System.setProperty("vbase.pending.folder", pend.toString());
    System.setProperty("vbase.identityDir", Files.createTempDirectory("vbase-id3").toString());
    final String oldUrl = vbase.fair.DiceService.url;
    vbase.fair.DiceService.url = "http://127.0.0.1:9";
    tb.badgeNow(true);
    expect("badge off: no file", Files.exists(vbase.pending.Pending.file("examplegame")), false);
    final java.lang.reflect.Field bs = TurnBased.class.getDeclaredField("badgeSource"), bl = TurnBased.class.getDeclaredField("badgeLabel");
    bs.setAccessible(true); bl.setAccessible(true); bs.set(null, "examplegame"); bl.set(null, "Example Game");
    tb.game = "abcd1234"; tb.seat = "Red"; tb.sideOf.put("Red", "Red");
    tb.badgeNow(true);
    final String f = new String(Files.readAllBytes(vbase.pending.Pending.file("examplegame")), StandardCharsets.UTF_8);
    expect("my move listed", f.contains("\"abcd1234\"") && f.contains("turn-based?m=ExampleGame&g=abcd1234"), true);
    tb.seat = "Blue"; tb.sideOf.put("Blue", "Blue");
    tb.badgeNow(true);
    expect("their move: none", new String(Files.readAllBytes(vbase.pending.Pending.file("examplegame")), StandardCharsets.UTF_8).contains("abcd1234"), false);
    bs.set(null, null); vbase.fair.DiceService.url = oldUrl;

    System.out.println(fails == 0 ? "ALL OK" : fails + " FAILED");
    System.exit(fails == 0 ? 0 : 1);
  }
}
