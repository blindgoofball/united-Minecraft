package com.nibblenerds.unitedminecraft.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.nibblenerds.unitedminecraft.client.NarrationHints;
import com.nibblenerds.unitedminecraft.client.settings.UnitedMinecraftConfig;

import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

/**
 * The Narrator setting for hints leaves out the game's operating instructions ("Press Tab to
 * navigate", "Left-click to pick up"), and only those. They are recognised here, while the text
 * still carries its translation key: by the time it reaches the collector it is a plain string,
 * and the element type cannot tell them from an item's tooltip, which vanilla files as a hint too.
 */
@Mixin(NarrationElementOutput.class)
public interface NarrationElementOutputMixin {
	@Inject(method = "add(Lnet/minecraft/client/gui/narration/NarratedElementType;Lnet/minecraft/network/chat/Component;)V",
			at = @At("HEAD"), cancellable = true)
	private void unitedMinecraft$filterOne(NarratedElementType type, Component contents, CallbackInfo ci) {
		if (isInstruction(type) && NarrationHints.isInstruction(contents)) {
			ci.cancel();
			Boolean checked = NarrationHints.checkboxState(contents);
			if (checked != null) {
				((NarrationElementOutput) this).add(type, Component.translatable(checked
						? "united_minecraft.narrate.checked" : "united_minecraft.narrate.not_checked"));
			}
		}
	}

	@Inject(method = "add(Lnet/minecraft/client/gui/narration/NarratedElementType;[Lnet/minecraft/network/chat/Component;)V",
			at = @At("HEAD"), cancellable = true)
	private void unitedMinecraft$filterMany(NarratedElementType type, Component[] contents, CallbackInfo ci) {
		if (isInstruction(type) && NarrationHints.allInstructions(contents)) {
			ci.cancel();
		}
	}

	private static boolean isInstruction(NarratedElementType type) {
		return (type == NarratedElementType.HINT || type == NarratedElementType.USAGE)
				&& !UnitedMinecraftConfig.get().narrateHints;
	}
}
