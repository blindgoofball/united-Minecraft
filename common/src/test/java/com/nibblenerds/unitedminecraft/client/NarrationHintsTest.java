package com.nibblenerds.unitedminecraft.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import net.minecraft.network.chat.Component;

class NarrationHintsTest {
	@Test
	void vanillaInstructionKeysAreInstructions() {
		for (String key : new String[] {
				"narrator.screen.usage", "narration.component_list.usage", "narration.selection.usage",
				"narration.tab_navigation.usage", "narration.tab_navigation.mac.usage",
				"narration.button.usage.focused", "narration.button.usage.hovered.open",
				"narration.slot.usage.hovered.pick_up", "narration.group_navigation.usage.slot",
				"narration.suggestion.usage.cycle.fixed", "narration.slider.usage.focused", "chat_screen.usage" }) {
			assertTrue(NarrationHints.isInstructionKey(key), key);
		}
	}

	@Test
	void contentKeysAreNot() {
		for (String key : new String[] {
				"narration.button", "narration.slot.title", "narration.slot.empty", "narration.count_and_item",
				"narrator.position.slot", "narrator.select", "narration.trade_offer.one_cost",
				"item.minecraft.diamond_sword", "enchantment.minecraft.sharpness", "chat_screen.title", "" }) {
			assertFalse(NarrationHints.isInstructionKey(key), key);
		}
		assertFalse(NarrationHints.isInstructionKey(null));
	}

	@Test
	void onlyTranslatableTextCanBeAnInstruction() {
		assertTrue(NarrationHints.isInstruction(Component.translatable("narration.slot.usage.focused.place", "x")));
		assertFalse(NarrationHints.isInstruction(Component.literal("Sharpness V")));
		assertFalse(NarrationHints.isInstruction(Component.translatable("enchantment.minecraft.sharpness")));
		assertFalse(NarrationHints.isInstruction(null));
	}

	@Test
	void aGroupIsDroppedOnlyWhenEveryPartIs() {
		Component usage = Component.translatable("narration.recipe.usage");
		Component close = Component.translatable("narration.recipe.usage.close");
		assertTrue(NarrationHints.allInstructions(usage, close));
		assertFalse(NarrationHints.allInstructions(usage, Component.literal("Sharpness V")));
		assertFalse(NarrationHints.allInstructions());
	}

	@Test
	void checkboxInstructionsCarryTheState() {
		assertEquals(Boolean.TRUE, NarrationHints.checkboxState(Component.translatable("narration.checkbox.usage.focused.uncheck")));
		assertEquals(Boolean.FALSE, NarrationHints.checkboxState(Component.translatable("narration.checkbox.usage.hovered.check")));
		assertNull(NarrationHints.checkboxState(Component.translatable("narration.checkbox.usage.focused")));
		assertNull(NarrationHints.checkboxState(Component.translatable("narration.button.usage.focused")));
	}
}
