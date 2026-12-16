package com.nibblenerds.unitedminecraft.client;

import com.nibblenerds.unitedminecraft.client.settings.UnitedMinecraftConfig.SlotPositionStyle;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;

/**
 * Rewrites the title vanilla gives a slot in an inventory or container screen - the item, the name
 * of its group and where it is in that group ("Diamond Sword, Hotbar slot, 2 out of 9", or in a grid
 * "Inventory slot, Column 3 of 9, row 2 of 3") - to the length the player asked for. Works from the
 * title's own translation key and arguments, so it does not depend on how the text is worded.
 */
public final class SlotLabels {
	private static final String TITLE_NAMED = "narration.slot.title.named";
	private static final String TITLE_LOCATED = "narration.slot.title.named.located";
	private static final String POSITION_LIST = "narrator.position.slot";
	private static final String POSITION_GRID = "narrator.position.grid";

	private SlotLabels() {
	}

	/** The title in the chosen style; vanilla's own when the style is Full or the title is not one this knows. */
	public static Component rebuild(SlotPositionStyle style, Component vanilla) {
		if (style == SlotPositionStyle.FULL || !(vanilla.getContents() instanceof TranslatableContents title)) {
			return vanilla;
		}
		Object[] args = title.getArgs();
		if (args.length < 2 || !(args[0] instanceof Component item) || !(args[1] instanceof Component group)) {
			return vanilla;
		}
		return switch (title.getKey()) {
			case TITLE_NAMED -> join(item, group);
			case TITLE_LOCATED -> {
				Component brief = args.length > 2 && args[2] instanceof Component location ? brief(group, location) : null;
				yield brief != null ? join(item, brief) : vanilla;
			}
			default -> vanilla;
		};
	}

	/** The group and position as a few words ("Hotbar 2", "Inventory, row 2, column 3"), or null for a position it does not know. */
	private static Component brief(Component group, Component location) {
		if (!(location.getContents() instanceof TranslatableContents position)) {
			return null;
		}
		Object[] args = position.getArgs();
		return switch (position.getKey()) {
			case POSITION_LIST -> args.length >= 1 && args[0] instanceof Number index
					? Component.translatable("united_minecraft.narrate.slot_brief_list", group, index.intValue())
					: null;
			// Column, columns, row, rows - vanilla's order.
			case POSITION_GRID -> args.length >= 4 && args[0] instanceof Number column && args[2] instanceof Number row
					? Component.translatable("united_minecraft.narrate.slot_brief_grid", group, row.intValue(), column.intValue())
					: null;
			default -> null;
		};
	}

	private static Component join(Component first, Component second) {
		return Component.translatable("united_minecraft.narrate.slot_join", first, second);
	}
}
