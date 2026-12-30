package com.nibblenerds.unitedminecraft.client.menu;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.Slot;

/**
 * What the anvil's result costs. The screen only paints this as text beside the slots, so it is no
 * part of any widget or tooltip and the game never says it. It is added to the result slot's
 * narration, in the screen's own words.
 */
public final class AnvilCostNarration {
	/** The cost from which the anvil refuses to make anything, outside Creative. */
	private static final int TOO_EXPENSIVE = 40;

	private AnvilCostNarration() {
	}

	/** @return what to add to {@code widget}'s narration, or null if it is not an anvil's result slot. */
	public static Component forSlot(SlotWidget widget, LocalPlayer player) {
		if (!(player.containerMenu instanceof AnvilMenu menu)) {
			return null;
		}
		Slot result = menu.getSlot(AnvilMenu.RESULT_SLOT);
		if (widget.slot() != result) {
			return null;
		}
		return describe(menu.getCost(), result.hasItem(), player.hasInfiniteMaterials(), result.mayPickup(player));
	}

	/** Follows {@code AnvilScreen#extractLabels}; the color it warns with is said in words. */
	static Component describe(int cost, boolean hasResult, boolean infiniteMaterials, boolean canTake) {
		if (cost <= 0) {
			return null;
		}
		if (cost >= TOO_EXPENSIVE && !infiniteMaterials) {
			return Component.translatable("container.repair.expensive");
		}
		if (!hasResult) {
			return null;
		}
		Component line = Component.translatable("container.repair.cost", cost);
		if (canTake) {
			return line;
		}
		return Component.empty()
				.append(line)
				.append(Component.literal(", "))
				.append(Component.translatable("united_minecraft.menu.anvil_not_enough_levels"));
	}
}
