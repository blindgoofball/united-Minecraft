package com.nibblenerds.unitedminecraft.client.mixin;

import com.nibblenerds.unitedminecraft.cane.WhiteCane;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Keeps a player tripped by the white cane lying down on the server, so everyone else sees
 * them on the floor. Applies on both sides, unlike the rest of this config.
 */
@Mixin(Player.class)
public abstract class CanePoseMixin {
	@Inject(method = "updatePlayerPose", at = @At("HEAD"), cancellable = true)
	private void unitedMinecraft$stayDown(CallbackInfo ci) {
		if ((Object) this instanceof ServerPlayer player && WhiteCane.isTripped(player.getUUID())) {
			player.setPose(Pose.SWIMMING);
			ci.cancel();
		}
	}
}
