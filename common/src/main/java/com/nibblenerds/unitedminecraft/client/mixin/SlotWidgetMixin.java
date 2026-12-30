package com.nibblenerds.unitedminecraft.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.nibblenerds.unitedminecraft.client.ItemDescriptions;
import com.nibblenerds.unitedminecraft.client.SlotLabels;
import com.nibblenerds.unitedminecraft.client.menu.AnvilCostNarration;
import com.nibblenerds.unitedminecraft.client.settings.UnitedMinecraftConfig;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;

/**
 * A slot's narration names its item and how many there are, which for a bundle is "Bundle" and no
 * more: how full it is, and what is in it, only appear as a picture in the tooltip. Add them, the
 * stack that would be taken out first leading, as {@link ItemDescriptions} always has. A damageable
 * item's durability is not in the tooltip either, so that is added the same way.
 */
@Mixin(SlotWidget.class)
public abstract class SlotWidgetMixin {
	@Shadow
	protected static native Component getItemNarration(ItemStack stack);

	/**
	 * Vanilla says what is on the cursor only inside a slot's usage text ("press to place X"), which
	 * the Narrator setting for hints removes and which is read only when that text changes, not on
	 * every move between slots. Put that fact after the slot's own name and contents - "Slot 3,
	 * empty, carrying Oak Log" - whatever the hints setting, and nothing when the cursor is empty.
	 * An anvil's result slot also says what it costs, see {@link AnvilCostNarration}.
	 */
	@Inject(method = "createNarrationTitle", at = @At("RETURN"), cancellable = true)
	private void unitedMinecraft$addCarried(Component name, Component position, CallbackInfoReturnable<Component> cir) {
		Component title = SlotLabels.rebuild(UnitedMinecraftConfig.get().slotPositionStyle, cir.getReturnValue());
		if (title != cir.getReturnValue()) {
			cir.setReturnValue(title);
		}
		if (Minecraft.getInstance().player == null) {
			return;
		}
		Component cost = AnvilCostNarration.forSlot((SlotWidget) (Object) this, Minecraft.getInstance().player);
		if (cost != null) {
			cir.setReturnValue(Component.empty()
					.append(cir.getReturnValue())
					.append(Component.literal(", "))
					.append(cost));
		}
		ItemStack carried = Minecraft.getInstance().player.containerMenu.getCarried();
		if (carried.isEmpty()) {
			return;
		}
		cir.setReturnValue(Component.empty()
				.append(cir.getReturnValue())
				.append(Component.literal(", "))
				.append(Component.translatable("united_minecraft.narrate.slot_carrying", getItemNarration(carried))));
	}

	/**
	 * A slot's label is the item's name and count; add what the tooltip does not say in words, as the
	 * hotbar does: how worn a damageable item is, and for a bundle what is in it.
	 */
	@Inject(method = "getItemNarration", at = @At("RETURN"), cancellable = true)
	private static void unitedMinecraft$addDetails(ItemStack stack, CallbackInfoReturnable<Component> cir) {
		BundleContents bundle = stack.get(DataComponents.BUNDLE_CONTENTS);
		boolean damageable = stack.isDamageableItem();
		if (!damageable && bundle == null) {
			return;
		}
		MutableComponent label = Component.empty().append(cir.getReturnValue());
		if (damageable) {
			label.append(Component.literal(", ")).append(Component.translatable(
					"united_minecraft.narrate.hotbar_durability",
					stack.getMaxDamage() - stack.getDamageValue(), stack.getMaxDamage()));
		}
		if (bundle != null && Minecraft.getInstance().player != null) {
			label.append(Component.literal(", ")).append(ItemDescriptions.describeBundle(bundle, Minecraft.getInstance().player));
		}
		cir.setReturnValue(label);
	}
}
