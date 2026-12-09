// BASE FILE: from RiverWanderer-Vassal/vassal-base at a release tag. Change it there, not in a copy.
package vbase.discord;

import java.util.Arrays;

/**
 * The status lines DiscordStatus makes from a module's Host, without Vassal or Discord. Prints ALL OK.
 * Usage: java -cp "out/classes:out/test:$VASSAL_LIB/*" vbase.discord.StatusTest
 */
public final class StatusTest {
  private static int fails = 0;

  private static void expect(String what, Object got, Object want) {
    final boolean ok = String.valueOf(want).equals(String.valueOf(got));
    if (!ok) fails++;
    System.out.println((ok ? "ok   " : "FAIL ") + what + ": " + got + (ok ? "" : "   (want " + want + ")"));
  }

  static DiscordStatus.Host host(String scenario) {
    return new DiscordStatus.Host() {
      @Override public String name() { return "Example Game"; }
      @Override public String asset() { return "example"; }
      @Override public String details() { return scenario == null ? name() : name() + " · " + scenario; }
    };
  }

  static DiscordStatus.Facts facts(DiscordStatus.Host h, String level) {
    final DiscordStatus.Facts f = new DiscordStatus.Facts(h);
    f.level = level; f.open = true; f.version = "1.2.0"; f.vassalVersion = "3.8.0"; f.details = h.details();
    return f;
  }

  public static void main(String[] args) {
    final DiscordStatus.Host h = host("Ligny");
    DiscordStatus.Facts f = facts(h, DiscordStatus.TURN);
    expect("solo", f.state(), "Solo");
    f.bot = true; f.turn = "Turn 3";
    expect("solo vs the bot, with the turn", f.state(), "Solo vs the bot · Turn 3");
    f.over = true;
    expect("game over", f.state(), "Solo vs the bot · Game over");
    f = facts(h, DiscordStatus.TURN); f.online = true; f.otherPlayers = Arrays.asList("Anna");
    expect("online, names hidden below everything", f.state(), "Online · 2 players");
    f.level = DiscordStatus.EVERYTHING;
    expect("online, names at everything", f.state(), "Online vs Anna");
    f = facts(h, DiscordStatus.GAME); f.turn = "Turn 3"; f.bot = true;
    expect("game level: no turn, no bot", f.state(), "Solo");
    expect("game level: the name only", f.toActivity().toJson().contains("\"details\":\"Example Game\""), true);
    f.level = DiscordStatus.TURN;
    expect("turn level: the scenario", f.toActivity().toJson().contains("\"details\":\"Example Game · Ligny\""), true);
    expect("picture and badge", f.toActivity().toJson().contains("\"large_image\":\"example\",\"large_text\":\"Example Game 1.2.0\""), true);
    f = facts(h, DiscordStatus.TURN); f.turnBased = "Turn-based · your move";
    expect("turn-based", f.state(), "Turn-based · your move");
    f.level = DiscordStatus.GAME;
    expect("turn-based at the game level", f.state(), "Turn-based");
    f = facts(h, DiscordStatus.TURN); f.settingUp = true;
    expect("setting up", f.state(), "Setting up");
    f.open = false;
    expect("opening", f.state(), "Opening a game");
    f.reviewing = true;
    expect("reviewing", f.state(), "Reviewing a log");

    // levels: stored as the English label (older modules), the level itself, or a translated label
    expect("level from English label", DiscordStatus.levelOf("The game only", h), DiscordStatus.GAME);
    expect("level from key", DiscordStatus.levelOf("everything", h), DiscordStatus.EVERYTHING);
    expect("level default", DiscordStatus.levelOf(null, h), DiscordStatus.TURN);
    final DiscordStatus.Host fr = new DiscordStatus.Host() {
      @Override public String name() { return "Jeu"; }
      @Override public String asset() { return "jeu"; }
      @Override public String text(String key, Object... a) { return key.equals("discord.level.nothing") ? "Rien" : key.equals("discord.solo") ? "Seul" : null; }
    };
    expect("translated label", DiscordStatus.levelOf("Rien", fr), DiscordStatus.NOTHING);
    expect("translated text", facts(fr, DiscordStatus.TURN).state(), "Seul");
    expect("English for a missing translation", DiscordStatus.t(fr, "discord.online"), "Online");
    expect("off under test", Boolean.getBoolean("vbase.test"), true);

    System.out.println(fails == 0 ? "ALL OK" : fails + " FAILED");
    System.exit(fails == 0 ? 0 : 1);
  }
}
