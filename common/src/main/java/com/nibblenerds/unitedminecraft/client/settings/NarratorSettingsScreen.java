package com.nibblenerds.unitedminecraft.client.settings;

import java.util.List;
import java.util.Locale;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** What the game says besides the name of the focused element: screen narration, on-screen titles and hotbar tooltips - see {@link com.nibblenerds.unitedminecraft.client.mixin.NarrationFilterMixin}. */
final class NarratorSettingsScreen extends SettingsListScreen {
	NarratorSettingsScreen() {
		super(Component.translatable("united_minecraft.narrator_settings_screen.title"));
	}

	@Override
	protected void addRows() {
		UnitedMinecraftConfig config = UnitedMinecraftConfig.get();
		int x = this.width / 2 - ROW_WIDTH / 2;
		int y = 0;

		y = addToggle(x, y, "united_minecraft.narrator_settings_screen.positions",
				config.narrateElementPositions, value -> config.narrateElementPositions = value);
		y = addToggle(x, y, "united_minecraft.narrator_settings_screen.hints",
				config.narrateHints, value -> config.narrateHints = value);
		y = addCycle(x, y, "united_minecraft.narrator_settings_screen.slot_position",
				List.of(UnitedMinecraftConfig.SlotPositionStyle.values()), config.slotPositionStyle,
				style -> Component.translatable("united_minecraft.narrator_settings_screen.slot_position." + style.name().toLowerCase(Locale.ROOT)),
				value -> config.slotPositionStyle = value);
		y = addToggle(x, y, "united_minecraft.settings_screen.title_narration_enabled",
				config.titleNarrationEnabled, value -> config.titleNarrationEnabled = value);
		y = addToggle(x, y, "united_minecraft.settings_screen.hotbar_tooltips_enabled",
				config.hotbarTooltipsEnabled, value -> config.hotbarTooltipsEnabled = value);

		addButton(x, y + ROW_SPACING, "united_minecraft.settings_screen.back", this::onClose);
	}

	@Override
	public void onClose() {
		UnitedMinecraftConfig.save();
		Minecraft.getInstance().gui.setScreen(new SettingsScreen());
	}
}
