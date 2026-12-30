package com.nibblenerds.unitedminecraft.client.combat;

import java.util.function.Predicate;

import com.nibblenerds.unitedminecraft.client.audio.CueVolume;
import com.nibblenerds.unitedminecraft.client.scanner.ScannerController;
import com.nibblenerds.unitedminecraft.client.settings.UnitedMinecraftConfig;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Counts the player in to a mace smash: while falling onto a locked mob, two evenly spaced
 * beats followed by a different one on the moment to press attack. The window to hit is often
 * only a tenth or two of a second, too short to react to a single sound, so the rhythm is what
 * lets the press be timed.
 *
 * <p>Each tick the fall is simulated forward to find how many ticks are left until the locked
 * mob can be hit with a smash. It assumes the camera is on the mob, which the Scanner lock and
 * Combat Mode's Lock On see to; with Combat Mode's Beacon style the aiming is the player's.
 */
public final class MaceCueController {
	private static final int MAX_SIMULATED_TICKS = 100;
	/** Taken off the real reach, so a prediction that is slightly out doesn't call a miss a hit. */
	private static final double REACH_MARGIN = 0.1;
	private static final double AIR_DRAG_HORIZONTAL = 0.91;
	private static final double AIR_DRAG_VERTICAL = 0.98;
	private static final float BEAT_VOLUME = 1.0f;
	private static final float COUNT_PITCH = 1.0f;
	private static final float STRIKE_PITCH = 2.0f;

	private static final MaceCountdown countdown = new MaceCountdown();

	private MaceCueController() {
	}

	public static void reset() {
		countdown.reset();
	}

	/** Call after whatever owns rotation this tick, so the target is this tick's. */
	public static void tick(Minecraft client, LocalPlayer player) {
		Entity target = lockedMob();
		if (!UnitedMinecraftConfig.get().maceCueEnabled || target == null || !canSmashSoon(player)) {
			countdown.reset();
			return;
		}
		// Rising again after the strike beat means a new fall: a smash bounces the player up.
		if (countdown.isDone() && player.getDeltaMovement().y() > 0.0) {
			countdown.reset();
		}

		Vec3 targetStep = new Vec3(target.getX() - target.xo, 0.0, target.getZ() - target.zo);
		int ticks = ticksUntilSmash(player.getBoundingBox(), player.getEyePosition(), player.getDeltaMovement(),
				player.getAttributeValue(Attributes.GRAVITY), player.fallDistance,
				target.getBoundingBox().inflate(target.getPickRadius()), targetStep,
				player.entityInteractionRange() - REACH_MARGIN,
				box -> !player.level().noCollision(player, box) || player.level().containsAnyLiquid(box));

		switch (countdown.update(ticks)) {
			case COUNT -> play(client, SoundEvents.NOTE_BLOCK_COW_BELL.value(), COUNT_PITCH);
			case STRIKE -> play(client, SoundEvents.NOTE_BLOCK_COW_BELL.value(), STRIKE_PITCH);
			case NONE -> {
			}
		}
	}

	private static Entity lockedMob() {
		Entity target = CombatModeController.ownsRotation() ? CombatModeController.target() : ScannerController.lockedTarget();
		if (target == null) {
			target = CombatModeController.target();
		}
		return target instanceof LivingEntity && target.isAlive() ? target : null;
	}

	private static boolean canSmashSoon(LocalPlayer player) {
		return player.getMainHandItem().getItem() instanceof MaceItem
				&& !player.onGround()
				&& !player.isFallFlying()
				&& !player.getAbilities().flying
				&& !player.isPassenger()
				&& !player.isInWater()
				&& !player.onClimbable()
				&& !player.hasEffect(MobEffects.SLOW_FALLING)
				&& !player.hasEffect(MobEffects.LEVITATION);
	}

	private static void play(Minecraft client, SoundEvent sound, float pitch) {
		client.getSoundManager().play(beat(sound, pitch));
	}

	/** Not positional: a falling player leaves a sound placed in the world behind within a tick. */
	private static SimpleSoundInstance beat(SoundEvent sound, float pitch) {
		return new SimpleSoundInstance(sound.location(), SoundSource.MASTER, CueVolume.scale(BEAT_VOLUME), pitch,
				SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.NONE, 0.0, 0.0, 0.0, true);
	}

	/** For the sound glossary. */
	public static SimpleSoundInstance previewBeat(boolean strike) {
		return beat(SoundEvents.NOTE_BLOCK_COW_BELL.value(), strike ? STRIKE_PITCH : COUNT_PITCH);
	}

	/**
	 * How many ticks of falling until a swing would smash the target: more than the smash
	 * height fallen, and the target in reach along the line from the eyes to its middle.
	 * Zero means now; -1 means never, because the player lands or passes by first.
	 *
	 * @param blocked whether the player's box at some spot would have landed on something
	 */
	static int ticksUntilSmash(AABB playerBox, Vec3 eye, Vec3 velocity, double gravity, double fallDistance,
			AABB targetBox, Vec3 targetStep, double reach, Predicate<AABB> blocked) {
		Vec3 offset = Vec3.ZERO;
		for (int tick = 0; tick <= MAX_SIMULATED_TICKS; tick++) {
			if (fallDistance > MaceItem.SMASH_ATTACK_FALL_THRESHOLD
					&& inReach(eye.add(offset), targetBox.move(targetStep.scale(tick)), reach)) {
				return tick;
			}
			Vec3 next = offset.add(velocity);
			if (blocked.test(playerBox.move(next))) {
				// A wall only stops the sideways movement; something underneath ends the fall.
				next = new Vec3(offset.x(), next.y(), offset.z());
				if (blocked.test(playerBox.move(next))) {
					return -1;
				}
				velocity = new Vec3(0.0, velocity.y(), 0.0);
			}
			offset = next;
			fallDistance += Math.max(0.0, -velocity.y());
			velocity = new Vec3(velocity.x() * AIR_DRAG_HORIZONTAL, (velocity.y() - gravity) * AIR_DRAG_VERTICAL,
					velocity.z() * AIR_DRAG_HORIZONTAL);
		}
		return -1;
	}

	private static boolean inReach(Vec3 eye, AABB target, double reach) {
		if (target.contains(eye)) {
			return true;
		}
		return target.clip(eye, target.getCenter()).map(hit -> hit.distanceTo(eye) <= reach).orElse(false);
	}
}
