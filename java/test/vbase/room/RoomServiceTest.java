// BASE FILE: from RiverWanderer-Vassal/vassal-base at a release tag. Change it there, not in a copy.
package vbase.room;

import vbase.fair.DiceService;

import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * A turn-based game through a running Fair Play service (a local copy: `npm run dev` in fairplay-service): open a
 * room, claim two seats, send the starting position in parts and a move, read them back whole, the room's turn
 * check, a move seen live. Skipped unless -Dvbase.diceUrl is given. Prints ALL OK.
 */
public final class RoomServiceTest {
  private static int fails = 0;

  private static void expect(String what, Object got, Object want) {
    final boolean ok = String.valueOf(want).equals(String.valueOf(got));
    if (!ok) fails++;
    System.out.println((ok ? "ok   " : "FAIL ") + what + ": " + got + (ok ? "" : "   (want " + want + ")"));
  }

  public static void main(String[] args) throws Exception {
    if (System.getProperty("vbase.diceUrl") == null) {
      System.out.println("SKIPPED: no -Dvbase.diceUrl (a local Fair Play service)");
      System.out.println("ALL OK");
      return;
    }
    final String g = DiceService.newGame(System.getProperty("vbase.diceModule", "Waterloo200"), "vassal-base room test");
    final RoomLink l = new RoomLink(g);
    final Identity red = Identity.in(Files.createTempDirectory("red")), blue = Identity.in(Files.createTempDirectory("blue"));
    final RoomLink.SeatToken rt = red.seatToken(g), bt = blue.seatToken(g);
    final Map<String, String> seats = new LinkedHashMap<>();
    seats.put("Red", "Red"); seats.put("Blue", "Blue");
    RoomLink.State st = l.open("Example Game 1.0", "Scenario 1", seats, "Red", 0);
    expect("room open", st.open, true);
    l.claim("Red", rt, "Anna", RoomLink.Notes.hash(red.notesSecret()));
    try { l.claim("Red", bt, "Ben", null); expect("a second claim on a seat", "accepted", "refused"); }
    catch (DiceService.Refused e) { expect("a second claim on a seat is refused", e.status, 409); }

    // the starting position, in parts, then Red's first move handing over to Blue
    final byte[] start = new byte[30_000];
    new java.util.Random(3).nextBytes(start);
    final List<String> parts = Frames.split(Frames.START, start);
    for (int i = 0; i < parts.size(); i++) l.send("Red", rt, i + 1, parts.get(i), false, new RoomLink.Awaiting("Red", "turn", "1"));
    final String move = Frames.split(Frames.COMMANDS, "+/p1/move\tRed moves").get(0);
    final RoomLink.Sent s = l.send("Red", rt, parts.size() + 1, move, false, new RoomLink.Awaiting("Blue", "turn", "1"));
    expect("the room counts every part", s.count, parts.size() + 1);
    expect("Blue to move", s.awaiting.seat, "Blue");
    try { l.send("Red", rt, s.count + 1, move, false, new RoomLink.Awaiting("Blue", "turn", "1")); expect("Red out of turn", "accepted", "refused"); }
    catch (DiceService.Refused e) { expect("Red out of turn is refused", e.status, 409); }

    // Blue joins: reads it all back
    l.claim("Blue", bt, "Ben", null);
    final List<RoomLink.Action> all = l.actions(0);
    final Frames.Assembler a = new Frames.Assembler();
    Frames.Payload first = null, second = null;
    for (RoomLink.Action x : all) { final Frames.Payload p = a.add(x.action); if (p != null) { if (first == null) first = p; else second = p; } }
    expect("the start comes back", first != null && java.util.Arrays.equals(first.bytes, start), true);
    expect("the move comes back", second == null ? null : second.text(), "+/p1/move\tRed moves");

    // live: Red follows while Blue moves
    final List<Map<?, ?>> seen = new CopyOnWriteArrayList<>();
    final java.net.http.WebSocket ws = l.live("Red", rt, seen::add, null);
    Thread.sleep(500);
    l.send("Blue", bt, s.count + 1, Frames.split(Frames.COMMANDS, "+/p2/move\tBlue moves").get(0), false, new RoomLink.Awaiting("Red", "turn", "2"));
    for (int i = 0; i < 50 && seen.stream().noneMatch(m -> "action".equals(m.get("type"))); i++) Thread.sleep(100);
    RoomLink.Action live = null;
    for (Map<?, ?> m : seen) if ("action".equals(m.get("type"))) live = RoomLink.actionOf(m);
    expect("Red sees Blue's move live", live == null ? null : new Frames.Assembler().add(live.action).text(), "+/p2/move\tBlue moves");
    ws.abort();
    st = l.state();
    expect("Red to move again", st.awaiting.seat, "Red");
    expect("both seats claimed", st.seats.stream().allMatch(x -> x.claimed), true);

    // The pending-moves helper's read-only key: needs the stand-in Discord of fairplay-service's discord-smoke.mjs
    // (-Dvbase.standIn=true, with wrangler dev started as that script says).
    if (System.getProperty("vbase.standIn") != null) {
      final String sec = red.notesSecret(), base = DiceService.url.replaceAll("/+$", "");
      final String link = RoomLink.Notes.linkUrl(DiceService.url, sec);
      final String state = java.net.URLDecoder.decode(link.replaceAll(".*[?&]state=([^&]*).*", "$1"), "UTF-8");
      final java.net.HttpURLConnection cb = (java.net.HttpURLConnection) new java.net.URL(base + "/discord/callback?code=a&state="
        + java.net.URLEncoder.encode(state, "UTF-8")).openConnection();
      expect("signed in with the stand-in Discord", cb.getResponseCode(), 200);
      final String g2 = DiceService.newGame(System.getProperty("vbase.diceModule", "Waterloo200"), "vassal-base badge test");
      final RoomLink l2 = new RoomLink(g2);
      l2.open("Example Game 1.0", "Scenario 2", seats, "Red", 0);
      l2.claim("Red", red.seatToken(g2), "Anna", RoomLink.Notes.hash(sec));
      final String key = RoomLink.Players.waitKey(DiceService.url, sec);
      final java.net.HttpURLConnection w = (java.net.HttpURLConnection) new java.net.URL(base + "/players/waiting").openConnection();
      w.setRequestProperty("Authorization", "Bearer " + key);
      final String body = new String(w.getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
      expect("the helper's key lists the game on Red's move", body.contains("\"" + g2 + "\"") && body.contains("Scenario 2") && body.matches("(?s).*\"active\":[1-9].*"), true);
      RoomLink.Players.dropWaitKeys(DiceService.url, sec);
      final java.net.HttpURLConnection w2 = (java.net.HttpURLConnection) new java.net.URL(base + "/players/waiting").openConnection();
      w2.setRequestProperty("Authorization", "Bearer " + key);
      expect("a dropped key reads nothing", w2.getResponseCode(), 401);

      // "Anyone up for a game?": signed in as the stand-in's user "a"; the service started as its scripts/ask-smoke.mjs says
      final TurnBased tb = new TurnBased(new TurnBased.Host() {
        public String serviceModule() { return "Waterloo200"; }
        public String awaiting() { return null; }
      });
      final java.lang.reflect.Field id = TurnBased.class.getDeclaredField("identity");
      id.setAccessible(true); id.set(tb, red);
      final AskForGame.Status as = tb.ask.status();
      expect("asking is on, signed in, on the server", as.on + " " + as.linked + " " + as.member + " " + (as.channelUrl != null), "true true true true");
      tb.ask.post("Scenario \"1\"", "French", "live", "evenings", "Our room");
      try { tb.ask.post(null, null, "either", " ", null); expect("a second ask at once", "accepted", "refused"); }
      catch (DiceService.Refused e) { expect("a second ask at once: too soon", tb.ask.why(e), tb.t("ask.tooSoon")); }
      final String posts = new String(new java.net.URL("http://127.0.0.1:8799/_msgs").openStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
      expect("the ask is in the channel", posts.contains("Scenario: Scenario \\\"1\\\"") && posts.contains("room **Our room**"), true);
      tb.ask.takeDown();
      expect("and comes down", new String(new java.net.URL("http://127.0.0.1:8799/_msgs").openStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).contains("Our room"), false);
    }

    System.out.println(fails == 0 ? "ALL OK" : fails + " FAILED");
    System.exit(fails == 0 ? 0 : 1);
  }
}
