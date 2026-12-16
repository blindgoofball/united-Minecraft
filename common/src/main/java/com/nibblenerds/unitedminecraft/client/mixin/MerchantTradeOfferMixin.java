package com.nibblenerds.unitedminecraft.client.mixin;

import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * A trade in the villager's offer list narrates each item as its whole tooltip, built with
 * {@code Screen.getTooltipFromItem}. That follows the Advanced Tooltips setting (F3+H), so with it
 * on every item in every trade also reads its registry id and how many data components it has -
 * "1 Emerald minecraft:emerald 7 components". Build those lines as a normal tooltip instead, the
 * way {@code ItemDescriptions} does: name, enchantments, effects and the rest stay, the debug lines
 * go. Mouse-over tooltips on the trade's items are drawn elsewhere and still show everything.
 */
@Mixin(targets = "net.minecraft.client.gui.screens.inventory.MerchantScreen$TradeOfferButton")
public abstract class MerchantTradeOfferMixin {
	@Redirect(method = "countAndItem",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;getTooltipFromItem(Lnet/minecraft/client/Minecraft;Lnet/minecraft/world/item/ItemStack;)Ljava/util/List;"))
	private List<Component> unitedMinecraft$normalTooltip(Minecraft minecraft, ItemStack stack) {
		return stack.getTooltipLines(Item.TooltipContext.of(minecraft.level), minecraft.player, TooltipFlag.NORMAL);
	}
}
