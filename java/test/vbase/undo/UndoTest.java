// BASE FILE: from RiverWanderer-Vassal/vassal-base at a release tag. Change it there, not in a copy.
package vbase.undo;

import VASSAL.build.module.Chatter;
import VASSAL.command.Command;

import java.util.ArrayList;
import java.util.List;

/**
 * Undo and Redo's rules, texts, buttons and the Vassal-command record, without a module.
 * Usage: java -cp "out/classes:out/test:$VASSAL_LIB/*" vbase.undo.UndoTest   (prints ALL OK or the failures)
 */
public final class UndoTest {
  private static int fails = 0;

  private static void expect(String what, Object got, Object want) {
    final boolean ok = String.valueOf(want).equals(String.valueOf(got));
    if (!ok) fails++;
    System.out.println((ok ? "ok   " : "FAIL ") + what + ": " + got + (ok ? "" : "   (want " + want + ")"));
  }

  /** A step that moves a counter on a shared board and back: its own undo, no Vassal needed. */
  static final class Shift extends Command {
    static int board = 0;
    final int by;
    Shift(int by) { this.by = by; }
    @Override protected void executeCommand() { board += by; }
    @Override protected Command myUndoCommand() { return new Shift(-by); }
  }

  public static void main(String[] args) {
    // the rules: back over your own steps, never past a reveal or the opponent's step; no limit solo
    final boolean[] rev = { false, false, true, false, false };
    final String[] side = { null, "A", "A", "B", "A" };
    expect("limit: back to just after the opponent's step", Undo.limit(5, i -> rev[i], i -> side[i], "A"), 4);
    expect("limit: solo has none", Undo.limit(5, i -> rev[i], i -> side[i], null), 1);
    expect("refusal: the last step was the opponent's", Undo.refusal(false, false, false, false, 4, i -> rev[i], i -> side[i], "A"), "ui.undo.ownOnly");
    expect("refusal: the last step revealed something", Undo.refusal(false, false, false, false, 3, i -> rev[i], i -> side[i], "A"), "ui.undo.revealed");
    expect("refusal: an observer never undoes", Undo.refusal(false, false, true, false, 5, i -> rev[i], i -> side[i], "A"), "ui.undo.watching");
    expect("refusal: none when allowed", Undo.refusal(false, false, false, false, 5, i -> rev[i], i -> side[i], "A"), null);

    // texts: English built in, the module's translation first, English for what it lacks
    expect("English text", Texts.EN.t("ui.redo.many", 3), "Puts back the steps you undid (3), one at a time, exactly as they were played.");
    final Texts fr = Texts.or((k, a) -> k.equals("ui.undo.name") ? "Annuler" : null);
    expect("a module's own text", fr.t("ui.undo.name"), "Annuler");
    expect("English for a text the module lacks", fr.t("ui.redo.name"), "Redo");
    for (String k : new String[] {"ui.undo.revealed", "ui.undo.ownOnly", "ui.undo.watching", "ui.undo.touchMove", "ui.undo.correction"})
      expect("English for refusal " + k, !Texts.EN.t(k).equals(k), true);

    // the Vassal-command record: undo sends the step's quiet undo, redo the step itself
    final List<Command> sent = new ArrayList<>();
    final Object[] me = { "A" };
    final VassalSteps s = new VassalSteps(() -> me[0]).send(sent::add);
    final int[] changes = { 0 };
    s.onChange(() -> changes[0]++);
    expect("a step's quiet undo has no chat line", hasChat(VassalSteps.quietUndo(new Shift(3).append(new Chatter.DisplayText(null, "* A moves *")))), false);
    final Command move = new Shift(5);   // (no chat line here: a chat line needs a module to show it)
    move.execute();
    s.record(move, "A moves", "A", false);
    expect("a step recorded", s.size() + " " + Shift.board, "1 5");
    expect("Undo offered for your own step", s.canUndo(), true);
    s.requestUndo();
    expect("undo takes it back", Shift.board, 0);
    expect("undo sent once", sent.size(), 1);
    expect("Redo offered", s.canRedo() + " " + s.redoSteps(), "true 1");
    s.requestRedo();
    expect("redo puts it back as played", Shift.board + " " + s.size(), "5 1");
    final Command roll = new Shift(1);
    roll.execute();
    s.record(roll, "A rolls", "A", true);
    expect("no undo past a roll", s.canUndo() + " " + s.refusal(), "false ui.undo.revealed");
    expect("a new step clears Redo", s.canRedo(), false);
    me[0] = null;   // solo: no limit
    expect("solo: the roll can be undone", s.canUndo(), true);
    me[0] = "A";
    final Command theirs = new Shift(10);
    theirs.execute();
    s.record(theirs, "B moves", "B", false);
    expect("never the opponent's step", s.refusal(), "ui.undo.ownOnly");
    expect("refusal in the module's words", s.texts(fr).undoWhyNot(), Texts.EN.t("ui.undo.ownOnly"));
    expect("every change told (3 records, an undo, a redo)", changes[0], 5);
    expect("quietUndo of nothing is nothing", VassalSteps.quietUndo(new Chatter.DisplayText(null, "x")).isNull(), true);

    // the buttons: hover says what Undo would take back, or why not; Redo its count
    {
      final VassalSteps solo = new VassalSteps(null).send(c -> { });
      final UndoRedo ur = new UndoRedo(solo, Texts.EN);
      ur.refresh(1, null);
      expect("Undo greyed with nothing done", ur.undo.isEnabled(), false);
      expect("its hover says so", ur.undo.getToolTipText().contains("Nothing to undo yet."), true);
      final Command m = new Shift(2); m.execute();
      solo.record(m, "moves", "A", false);
      ur.refresh(2, solo.lastLabel());
      expect("Undo names the step it takes back", ur.undo.isEnabled() + " " + ur.undo.getToolTipText().contains("Takes back your last step: moves"), "true true");
      solo.requestUndo();
      ur.refresh(1, null);
      expect("Redo counts what it puts back", ur.redo.isEnabled() + " " + ur.redo.getToolTipText().contains("Puts back the step you undid"), "true true");
      expect("the two buttons are a pair", ur.pair().getComponentCount(), 2);
    }

    System.out.println(fails == 0 ? "ALL OK" : fails + " FAILURES");
    System.exit(fails == 0 ? 0 : 1);
  }

  private static boolean hasChat(Command c) {
    if (c instanceof Chatter.DisplayText) return true;
    for (Command s : c.getSubCommands()) if (hasChat(s)) return true;
    return false;
  }
}
