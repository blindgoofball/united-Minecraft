package com.nibblenerds.unitedminecraft.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import org.junit.jupiter.api.Test;

import com.nibblenerds.unitedminecraft.client.settings.UnitedMinecraftConfig.SlotPositionStyle;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;

class SlotLabelsTest {
	private static final Component ITEM = Component.literal("Diamond Sword");
	private static final Component HOTBAR = Component.literal("Hotbar");

	private static Component located(Component group, Component location) {
		return Component.translatable("narration.slot.title.named.located", ITEM, group, location);
	}

	private static Component list(int index, int count) {
		return Component.translatable("narrator.position.slot", index, count);
	}

	private static Component grid(int column, int columns, int row, int rows) {
		return Component.translatable("narrator.position.grid", column, columns, row, rows);
	}

	/** The key and the arguments, since the text itself needs the language file. */
	private static String describe(Component text) {
		TranslatableContents contents = (TranslatableContents) text.getContents();
		StringBuilder out = new StringBuilder(contents.getKey());
		for (Object arg : contents.getArgs()) {
			out.append(" | ").append(arg instanceof Component c && c.getContents() instanceof TranslatableContents t
					? "(" + describe(c) + ")" : arg instanceof Component c ? c.getString() : arg);
		}
		return out.toString();
	}

	@Test
	void fullLeavesTheTitleAlone() {
		Component vanilla = located(HOTBAR, list(2, 9));
		assertSame(vanilla, SlotLabels.rebuild(SlotPositionStyle.FULL, vanilla));
	}

	@Test
	void briefKeepsTheGroupAndTheNumberInAList() {
		Component brief = SlotLabels.rebuild(SlotPositionStyle.BRIEF, located(HOTBAR, list(2, 9)));
		assertEquals("united_minecraft.narrate.slot_join | Diamond Sword | "
				+ "(united_minecraft.narrate.slot_brief_list | Hotbar | 2)", describe(brief));
	}

	@Test
	void briefReadsAGridAsRowThenColumn() {
		Component brief = SlotLabels.rebuild(SlotPositionStyle.BRIEF, located(HOTBAR, grid(3, 9, 2, 3)));
		assertEquals("united_minecraft.narrate.slot_join | Diamond Sword | "
				+ "(united_minecraft.narrate.slot_brief_grid | Hotbar | 2 | 3)", describe(brief));
	}

	@Test
	void aSlotWithAGroupButNoPositionDropsTheWordSlot() {
		Component vanilla = Component.translatable("narration.slot.title.named", ITEM, Component.literal("Result"));
		assertEquals("united_minecraft.narrate.slot_join | Diamond Sword | Result",
				describe(SlotLabels.rebuild(SlotPositionStyle.BRIEF, vanilla)));
	}

	@Test
	void anythingItDoesNotKnowIsLeftAsVanillaHadIt() {
		Component noGroup = Component.translatable("narration.slot.title", ITEM);
		Component unknownPosition = located(HOTBAR, Component.translatable("narrator.position.other", 1, 2));
		Component literal = Component.literal("Something else");
		assertSame(noGroup, SlotLabels.rebuild(SlotPositionStyle.BRIEF, noGroup));
		assertSame(unknownPosition, SlotLabels.rebuild(SlotPositionStyle.BRIEF, unknownPosition));
		assertSame(literal, SlotLabels.rebuild(SlotPositionStyle.BRIEF, literal));
	}
}
