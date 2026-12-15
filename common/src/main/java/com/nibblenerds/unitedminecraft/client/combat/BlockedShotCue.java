package com.nibblenerds.unitedminecraft.client.combat;

import com.nibblenerds.unitedminecraft.client.audio.CueVolume;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * A lock-on (the Scanner's, or Combat Mode's) that is aiming a bow, crossbow or trident at its
 * target has done everything it can, so it says when the shot still would not land: a dull thud,
 * repeating, while the arrow would reach the target if nothing solid were in the way, but
 * something is. A shot that would miss for any other reason - an under-drawn bow, a target too
 * far - stays silent, since the lock is already doing all the aiming there is.
 */
public final class BlockedShotCue {
	static final float VOLUME = 0.8f;
	static final float PITCH = 0.7f;
	private static final double MARGIN_BLOCKS = 0.4;
	private static final int INTERVAL_TICKS = 8;

	private static int ticksUntilCue;

	private BlockedShotCue() {
	}

	public static void reset() {
		ticksUntilCue = 0;
	}

	/** Called each tick right after the lock-on has aimed at {@code target} with a projectile of {@code speed}. */
	public static void check(LocalPlayer player, Entity target, double speed) {
		Vec3 velocity = target.position().subtract(target.oldPosition());
		boolean blocked = ShotSimulator.fly(player, target, velocity, speed, MARGIN_BLOCKS, false) == ShotSimulator.Shot.STOPPED_BY_BLOCK
				&& ShotSimulator.fly(player, target, velocity, speed, MARGIN_BLOCKS, true) == ShotSimulator.Shot.HIT;
		if (!blocked) {
			ticksUntilCue = 0;
			return;
		}
		if (--ticksUntilCue > 0) {
			return;
		}
		ticksUntilCue = INTERVAL_TICKS;
		Vec3 eye = player.getEyePosition();
		Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(SoundEvents.NOTE_BLOCK_BASEDRUM.value(),
				SoundSource.MASTER, CueVolume.scale(VOLUME), PITCH, player.getRandom(), eye.x, eye.y, eye.z));
	}
}
