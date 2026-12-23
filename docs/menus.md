# Menus and advancements

[Documentation index](README.md)

On this page: [Container menus and Creative](#container-menus-and-creative) | [Advancements](#advancements)

## Container menus and Creative

Chests, furnaces, crafting tables, anvils, brewing stands, enchanting tables, the
Recipe Book, your own inventory and the Creative inventory use the game's own keyboard
navigation and narration, with a few additions:

- Opening your inventory or a container puts keyboard focus on a slot straight away, so you
  hear it without pressing Tab: the top-left slot of the main inventory grid on your own inventory screen, or the first slot of the
  chest, dispenser or other container. (The Creative inventory keeps its search box focus.)
- Arrow keys move between slot groups too: down from the bottom row of your inventory reaches
  the hotbar. The General setting **Arrow Keys Stay Within a Slot Group** (off by default) makes
  an arrow key at the edge of a group do nothing instead; Tab still moves between groups.
- On your own inventory, the crafting table and the furnaces, arrow keys never pass between the slots
  and the Recipe Book button or its panel, in either direction; Tab crosses over.

- **Letters** jump to the next slot in the same group whose item name starts with that
  letter, wrapping around, so repeating it cycles through every match. A letter with
  Ctrl or Alt held is left to the game, so Alt+Q (drop one item), Ctrl+Q (drop the
  stack) and Ctrl+F (swap with the off-hand) still work. E does not close these screens; Escape does.
- In the Recipe Book, a letter jumps to the next recipe group whose item name starts with it,
  on this page or another, wrapping around. Ctrl+T (the game's chat key with Ctrl held) moves to
  the Recipe Book's search box; a plain T is a letter.
- **Page Down / Page Up** on a slot holding a bundle step its selected item forward or back,
  wrapping, and say which is now selected and how many there are. The selected item is the one
  Ctrl+Enter takes out. Both keys are rebindable in the Keybindings screen. The Creative
  inventory has no bundle selection.
- **Backspace** drops the stack on your cursor into the world, and **Ctrl+Backspace** drops one
  item from it, the way clicking outside the window does with the left and right button. Both
  are rebindable in the Keybindings screen.
- **Ctrl+D** on a slot holding a block says what it is made of: its grain, color and texture,
  which the game never says. It is rebindable in the Keybindings screen.
- A bundle's slot also says how full it is and what is in it, the selected item first.
- A slot holding a damageable item (tools, weapons, armor) says its durability after its name, as the hotbar does.
- An anvil's result slot says its enchantment cost after its name, and **Not enough levels** when
  you cannot afford it. When the work is too expensive the empty result slot says **Too Expensive!**
- A slot is said again when what is in it changes while you are on it.

## Advancements

Each tab of the advancements screen is a tree, and the keys walk it like one. Opening
the screen narrates the current tab and how many of its advancements are done.

- **Up/Down** move through the tab from top to bottom, every branch open.
- **Right** enters an advancement's first child; **Left** returns to its parent.
- **Home/End** jump to the first or last advancement.
- **Tab / Shift+Tab** change tab, narrating its name and progress.

Each stop narrates the title (plus Challenge or Goal where it is one), whether it is
completed or its progress so far, the description, and its place in the list. The
screen scrolls to it and shows its usual hover box, so a sighted helper sees the same
thing. Advancements that are hidden until earned stay out of the list until you earn
them. The arrows and Tab rebind in the Keybindings screen, under Inventory Screens.
