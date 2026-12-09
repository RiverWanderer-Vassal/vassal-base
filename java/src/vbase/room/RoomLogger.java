// BASE FILE: from RiverWanderer-Vassal/vassal-base at a release tag. Change it there, not in a copy.
package vbase.room;

import VASSAL.build.module.BasicLogger;
import VASSAL.command.Command;

/**
 * Vassal's logger, which also hands every command this player makes to a turn-based game's room ({@link TurnBased}).
 * Every move, chat line and roll passes through the logger (GameModule.sendAndLog), so nothing a module does by its own
 * code or by Vassal's drags and menus is missed. A module puts it in its buildFile in place of
 * {@code VASSAL.build.module.BasicLogger} (vassal-module-core does when the module has custom code); it is
 * Vassal's own logger in every other way.
 */
public class RoomLogger extends BasicLogger {
  @Override public void log(Command c) {
    super.log(c);
    TurnBased.logged(c);
  }
}
