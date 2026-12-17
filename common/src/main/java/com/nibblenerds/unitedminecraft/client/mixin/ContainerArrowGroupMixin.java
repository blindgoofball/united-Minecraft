package com.nibblenerds.unitedminecraft.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.mojang.blaze3d.platform.InputConstants;
import com.nibblenerds.unitedminecraft.client.menu.SlotChangeNarration;
import com.nibblenerds.unitedminecraft.client.settings.UnitedMinecraftConfig;

import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.components.inventory.SlotGroup;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.AbstractRecipeBookScreen;
import net.minecraft.client.input.KeyEvent;

/**
 * With "Arrow Keys Stay Within a Slot Group" on, an arrow key in an inventory or container screen
 * that would carry focus out of the slot group it is in - down from the bottom of the inventory
 * into the hotbar, say - does nothing. Vanilla still works out where the key would go; this only
 * declines to move there. Tab still crosses groups.
 */
@Mixin(Screen.class)
public abstract class ContainerArrowGroupMixin {
	@Shadow
	protected abstract void changeFocus(ComponentPath path);

	@Unique
	private boolean unitedMinecraft$arrowKey;

	@Inject(method = "keyPressed(Lnet/minecraft/client/input/KeyEvent;)Z", at = @At("HEAD"))
	private void unitedMinecraft$noteArrowKey(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
		int key = event.key();
		unitedMinecraft$arrowKey = key == InputConstants.KEY_LEFT || key == InputConstants.KEY_RIGHT
				|| key == InputConstants.KEY_UP || key == InputConstants.KEY_DOWN;
	}

	@Redirect(method = "keyPressed(Lnet/minecraft/client/input/KeyEvent;)Z",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;changeFocus(Lnet/minecraft/client/gui/ComponentPath;)V"))
	private void unitedMinecraft$keepInGroup(Screen screen, ComponentPath path) {
		// Arrow keys never carry focus from a slot to the recipe book button or its panel, whatever
		// the setting; other container screens keep their buttons (a villager's trades, an
		// enchanting table's options) within the arrow keys' reach.
		// The same the other way: from the recipe book or its button, an arrow key does not drop
		// into the inventory, where Tab would be needed to get back.
		if (unitedMinecraft$arrowKey && screen instanceof AbstractRecipeBookScreen<?>) {
			boolean onSlot = SlotChangeNarration.focusedSlot(screen) != null;
			ComponentPath current = screen.getCurrentFocusPath();
			boolean toSlot = path.leafComponent() instanceof SlotWidget;
			if (onSlot != toSlot && (onSlot || current != null)) {
				return;
			}
		}
		if (unitedMinecraft$arrowKey && UnitedMinecraftConfig.get().arrowKeysStayInSlotGroup
				&& screen instanceof AbstractContainerScreen<?> container
				&& container.getFocused() instanceof SlotGroup current
				&& !(path.leafComponent() instanceof SlotWidget slot
						&& current.children().contains(slot))) {
			return;
		}
		changeFocus(path);
	}
}
