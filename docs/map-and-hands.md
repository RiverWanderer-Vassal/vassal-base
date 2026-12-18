# Map buttons and hand windows (`vbase.ui`)

The "Vassal+" map options and flexible hand windows (Mark, 2026-12-18), from the C&C UE modules' board buttons and
hand window, made for Vassal maps so every module has them.

## Map buttons (`MapButtons.add(map, comment)`)
Small rounded buttons at the top right of a map's visible area, staying there as the map scrolls: **zoom in**, **zoom
out**, **the whole map** (fits all of it in the window, never above 100%), and optionally a **comment** button (a
speech bubble: the game's comment on this moment, for the test report). They float over the map in the window's
layered pane, so a click on them never reaches the pieces below; hovering names each one. Call once per map, after the
map is built:
```java
vbase.ui.MapButtons.add(map, null);                // three buttons
vbase.ui.MapButtons.add(map, MyGame::comment);     // and the comment button
```

## Hand windows (`HandWindows.manage(hand, prefix)`)
A player hand or private map in a window of its own:
- opens **fitted to its contents** the first time, at most 80% of the screen;
- may be **moved and resized** at will;
- opens again **where and at the size the player left it**, kept for each arrangement of screens ("1440x900", or
  "1440x900+2560x1440" with a monitor), so plugging a monitor in or out brings back the layout used with it;
- is always kept on a screen (a window left on a monitor that is gone comes back).

Kept on this computer (java.util.prefs, `<prefix>/handWindows`), never in the game's saves. A game's own hand panel in
a window can use `HandWindows.manage(component, prefix, name, sizeSupplier)`.
