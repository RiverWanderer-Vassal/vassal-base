// BASE FILE: from RiverWanderer-Vassal/vassal-base at a release tag. Change it there, not in a copy.
package vbase.fair;

import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * Discord sign-in and bans for Fair Play games, through a running Fair Play service and its stand-in Discord
 * (fairplay-service scripts/bans-smoke.mjs says how: REQUIRE_SIGNIN=Waterloo200, BAN_SYNC_MINUTES=0). Skipped unless
 * -Dvbase.diceUrl and -Dvbase.standIn are given. Prints ALL OK.
 */
public final class FairSignInTest {
  private static int fails = 0;
  private static final String STAND_IN = "http://127.0.0.1:8799";

  private static void expect(String what, Object got, Object want) {
    final boolean ok = String.valueOf(want).equals(String.valueOf(got));
    if (!ok) fails++;
    System.out.println((ok ? "ok   " : "FAIL ") + what + ": " + got + (ok ? "" : "   (want " + want + ")"));
  }

  private static String secret() { return Fair.nonce() + Fair.nonce(); }

  private static int post(String url, String body) throws Exception {
    final HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
    c.setRequestMethod("POST"); c.setDoOutput(true);
    c.getOutputStream().write(body.getBytes(StandardCharsets.UTF_8));
    return c.getResponseCode();
  }

  private static void link(String s, String code) throws Exception {
    final String u = DiceService.field(DiceService.post("/players/link", "{\"secret\":\"" + s + "\"}"), "url");
    final String state = java.net.URLDecoder.decode(u.replaceAll(".*[?&]state=([^&]*).*", "$1"), "UTF-8");
    final HttpURLConnection cb = (HttpURLConnection) new URL(DiceService.url.replaceAll("/+$", "") + "/discord/callback?code=" + code
      + "&state=" + java.net.URLEncoder.encode(state, "UTF-8")).openConnection();
    expect("signed in with the stand-in Discord", cb.getResponseCode(), 200);
  }

  private static DiceService.Refused refusal(String module) {
    try { DiceService.newGame(module, "sign-in test"); return null; }
    catch (DiceService.Refused e) { return e; }
    catch (Exception e) { throw new RuntimeException(e); }
  }

  public static void main(String[] args) throws Exception {
    // offline: what the refusals mean
    expect("401 asks for sign-in", new DiceService.Refused(401, "sign in with Discord first").signIn(), true);
    expect("403 banned", new DiceService.Refused(403, "this account is banned from Fair Play").banned(), true);
    expect("another 403 is not a ban", new DiceService.Refused(403, "that seat is not yours").banned(), false);
    if (System.getProperty("vbase.diceUrl") == null || System.getProperty("vbase.standIn") == null) {
      System.out.println("SKIPPED: no -Dvbase.diceUrl and -Dvbase.standIn (a local Fair Play service and stand-in Discord)");
      System.out.println(fails == 0 ? "ALL OK" : fails + " FAILED");
      System.exit(fails == 0 ? 0 : 1);
    }
    post(STAND_IN + "/_ban", "{\"perm\":true}");
    post(STAND_IN + "/_ban", "{\"id\":\"222\",\"on\":false}");
    final String a = secret();
    DiceService.player = () -> a;
    DiceService.Refused r = refusal("Waterloo200");
    expect("not signed in: a module that needs it says sign in", r != null && r.signIn(), true);
    expect("a module that doesn't need it starts a game", refusal("CCNue"), null);
    link(a, "b");
    expect("signed in: the game starts (the secret is sent)", refusal("Waterloo200"), null);
    DiceService.player = () -> null;
    r = refusal("Waterloo200");
    expect("without the secret it is refused again", r != null && r.signIn(), true);
    DiceService.player = () -> a;
    post(STAND_IN + "/_ban", "{\"id\":\"222\",\"on\":true}");
    DiceService.player = () -> null;
    refusal("CCNue"); Thread.sleep(1500);   // a new game copies the ban list (BAN_SYNC_MINUTES 0)
    DiceService.player = () -> a;
    r = refusal("Waterloo200");
    expect("banned: refused, and said so", r != null && r.banned(), true);
    post(STAND_IN + "/_ban", "{\"id\":\"222\",\"on\":false}");
    DiceService.player = () -> null;   // the list is copied when a game starts: an unbanned one starts it
    refusal("CCNue"); Thread.sleep(1500);
    DiceService.player = () -> a;
    expect("unbanned: the game starts", refusal("Waterloo200"), null);
    System.out.println(fails == 0 ? "ALL OK" : fails + " FAILED");
    System.exit(fails == 0 ? 0 : 1);
  }
}
