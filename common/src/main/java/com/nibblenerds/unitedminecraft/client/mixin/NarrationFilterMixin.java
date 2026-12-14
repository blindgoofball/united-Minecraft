package com.nibblenerds.unitedminecraft.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.nibblenerds.unitedminecraft.client.settings.UnitedMinecraftConfig;

import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationThunk;

/**
 * Every part of a screen's narration - names, positions ("3 of 9"), hints and usage ("Press Tab
 * to navigate") - is added to the collector by element type, so leaving a type out here leaves it
 * out of what is spoken, wherever in the game it came from. Controlled by the Narrator settings.
 */
@Mixin(targets = "net.minecraft.client.gui.narration.ScreenNarrationCollector$Output")
public abstract class NarrationFilterMixin {
	@Inject(method = "add(Lnet/minecraft/client/gui/narration/NarratedElementType;Lnet/minecraft/client/gui/narration/NarrationThunk;)V",
			at = @At("HEAD"), cancellable = true)
	private void unitedMinecraft$filter(NarratedElementType type, NarrationThunk<?> contents, CallbackInfo ci) {
		UnitedMinecraftConfig config = UnitedMinecraftConfig.get();
		if (type == NarratedElementType.POSITION && !config.narrateElementPositions
				|| (type == NarratedElementType.HINT || type == NarratedElementType.USAGE) && !config.narrateHints) {
			ci.cancel();
		}
	}
}
