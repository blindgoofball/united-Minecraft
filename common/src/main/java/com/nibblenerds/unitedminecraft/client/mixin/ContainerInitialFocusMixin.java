package com.nibblenerds.unitedminecraft.client.mixin;

import java.util.Comparator;
import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.gui.components.inventory.SlotGroup;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.inventory.Slot;

/**
 * Opening an inventory or a container leaves keyboard focus nowhere, or somewhere other than a
 * slot, until Tab is pressed. Put it on the first slot of the first slot group in tab order -
 * the top-left slot of the main grid on the player's own inventory, the first slot of a chest or dispenser - after
 * vanilla's own initial focus, and before the opening narration, which then reads that slot.
 */
@Mixin(Screen.class)
public abstract class ContainerInitialFocusMixin {
	@Inject(method = "setInitialFocus()V", at = @At("TAIL"))
	private void unitedMinecraft$focusFirstSlot(CallbackInfo ci) {
		Object self = this;
		if (!(self instanceof AbstractContainerScreen<?> screen) || self instanceof CreativeModeInventoryScreen) {
			return;
		}
		boolean playerInventory = self instanceof InventoryScreen;
		SlotGroup group = screen.children().stream()
				.filter(SlotGroup.class::isInstance).map(SlotGroup.class::cast)
				.filter(g -> !g.children().isEmpty())
				// The player's own screen starts in the main inventory rather than the armor and
				// crafting slots that come first in tab order.
				.filter(g -> !playerInventory || g.children().get(0).slot().getSection() == Slot.Section.INVENTORY)
				.min(Comparator.comparingInt(SlotGroup::getTabOrderGroup))
				.orElse(null);
		if (group == null) {
			return;
		}
		List<SlotWidget> slots = group.children();
		screen.setFocused(group);
		group.setFocused(slots.get(0));
	}
}
