package vbase.open;

import java.io.File;
import java.nio.file.Files;

public class OpenMarkerTest {
  private static int bad;

  private static void expect(String what, Object got, Object want) {
    final boolean ok = want == null ? got == null : want.equals(got);
    System.out.println((ok ? "ok   " : "FAIL ") + what + (ok ? "" : ": got " + got + ", want " + want));
    if (!ok) bad++;
  }

  public static void main(String[] a) throws Exception {
    final File dir = Files.createTempDirectory("openmarker").toFile();
    final File vmod = new File(dir, "ExampleGame.vmod");
    Files.write(vmod.toPath(), new byte[] {1});
    expect("the marker sits beside the .vmod, hidden", OpenMarker.markerFor(vmod).getName(), ".ExampleGame.vmod.open");
    expect("a player's own copy (no stub) is not a delivered build", OpenMarker.delivered(vmod), false);
    OpenMarker.start(vmod);
    expect("no marker for a player's own copy", OpenMarker.markerFor(vmod).exists(), false);
    OpenMarker.stop();

    Files.write(new File(dir, "ExampleGame-v0.1.0.txt").toPath(), "Version: 0.1.0\n".getBytes());
    expect("a stub beside it marks a delivered build", OpenMarker.delivered(vmod), true);
    OpenMarker.start(vmod);
    final long t0 = System.currentTimeMillis();
    while (!OpenMarker.markerFor(vmod).exists() && System.currentTimeMillis() - t0 < 5000) Thread.sleep(20);
    final long now = System.currentTimeMillis();
    expect("open: a fresh marker names the computer", OpenMarker.openOn(vmod, now) != null, true);
    expect("a stale marker means closed (crash or sleep)", OpenMarker.openOn(vmod, now + OpenMarker.STALE_MS + 1000), null);
    final String text = new String(Files.readAllBytes(OpenMarker.markerFor(vmod).toPath()));
    expect("the marker holds the heartbeat deliver.sh reads", text.contains("\nheartbeat: "), true);
    OpenMarker.stop();
    expect("closing the module removes the marker", OpenMarker.markerFor(vmod).exists(), false);
    expect("and then it is not open", OpenMarker.openOn(vmod, System.currentTimeMillis()), null);

    final File ue = new File(dir, "CCNapoleonicsUltimate.vmod");
    Files.write(ue.toPath(), new byte[] {1});
    Files.write(new File(dir, "CCNapoleonicsUltimate.txt").toPath(), "0.1.300\n".getBytes());
    expect("a UE drop's fixed-name stub counts too", OpenMarker.delivered(ue), true);

    System.out.println(bad == 0 ? "ALL OK" : bad + " FAILED");
    if (bad != 0) System.exit(1);
  }
}
