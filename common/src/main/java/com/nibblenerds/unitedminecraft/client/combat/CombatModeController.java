package com.nibblenerds.unitedminecraft.client.combat;

import com.nibblenerds.unitedminecraft.client.AccessibilityTickHandler;
import com.nibblenerds.unitedminecraft.client.AngleAssistController;
import com.nibblenerds.unitedminecraft.client.BuildModeController;
import com.nibblenerds.unitedminecraft.client.CameraUtil;
import com.nibblenerds.unitedminecraft.client.MapBeaconController;
import com.nibblenerds.unitedminecraft.client.WaterExitController;
import com.nibblenerds.unitedminecraft.client.autowalk.AutoWalkController;
import com.nibblenerds.unitedminecraft.client.scanner.ScannerController;
import com.nibblenerds.unitedminecraft.client.audio.CueVolume;
import com.nibblenerds.unitedminecraft.client.audio.ModeToggleSound;
import com.nibblenerds.unitedminecraft.client.settings.UnitedMinecraftConfig;
import java.util.HashMap;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.monster.zombie.ZombifiedPiglin;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Toggleable "combat mode": continuously locks onto whichever hostile mob is nearest,
 * switching target the moment a closer one shows up, rather than sticking to one target
 * until it dies or is released like the Scanner's own lock-on does. Meant for an actual
 * fight against more than one attacker, where manually re-targeting between hits isn't
 * practical.
 *
 * <p>A candidate has to be meaningfully closer than the current target (see
 * {@link #SWITCH_MARGIN}) to actually steal the lock, not just momentarily nearer by a few
 * blocks - otherwise two similarly-distant mobs could make the lock flicker between them
 * every tick as they move.
 *
 * <p>Owns rotation entirely while active, the same as the Scanner's own lock-on and Build
 * Mode - so turning it on cancels either of those if they were running (Build Mode's own
 * toggle key is also blocked while this is active, so it can't be turned back on
 * underneath it - see {@link AccessibilityTickHandler}). Movement isn't touched at all -
 * you can still walk, strafe, and jump freely while your aim stays locked onto the
 * nearest threat.
 */
public final class CombatModeController {
	private static final double SCAN_RANGE = 32.0;
	private static final double SWITCH_MARGIN = 1.0;
	/**
	 * How long a zombified piglin still counts as angry after its aggressive flag was last seen
	 * set. The flag drops for half of every attack cooldown while the piglin is in melee range
	 * (vanilla's {@code ZombieAttackGoal} only raises its arms for the second half), so reading it
	 * on its own would drop the lock between every hit.
	 */
	private static final long PIGLIN_ANGER_MEMORY_TICKS = 100;

	private static boolean enabled;
	private static Entity target;
	// Starts true so a fresh world/session doesn't immediately narrate a false "ready" cue -
	// same reasoning as this mod's other edge-triggered ambient narration.
	private static boolean attackReadyLastTick = true;
	/** Game time each zombified piglin was last seen aggressive, by entity id - see {@link #isCalmNeutral}. */
	private static final Map<Integer, Long> piglinLastAggressive = new HashMap<>();

	private CombatModeController() {
	}

	/** Combat Mode is switched on, in either style. */
	public static boolean isActive() {
		return enabled;
	}

	/**
	 * Combat Mode is on <em>and</em> taking over the camera - only the Lock On style does; the
	 * Beacon style leaves rotation to the player. Everything that asks "is something else steering
	 * the camera?" wants this, not {@link #isActive}.
	 */
	public static boolean ownsRotation() {
		return enabled && !isBeaconStyle() && !BowBeaconController.pausesLock();
	}

	private static boolean isBeaconStyle() {
		return UnitedMinecraftConfig.get().combatStyle == UnitedMinecraftConfig.CombatStyle.BEACON;
	}

	/** The mob Combat Mode has picked, in either style, or null. */
	static Entity target() {
		return enabled ? target : null;
	}

	public static void reset() {
		enabled = false;
		CombatBeacon.stop();
		target = null;
		attackReadyLastTick = true;
		piglinLastAggressive.clear();
	}

	public static void toggle(Minecraft client, LocalPlayer player) {
		enabled = !enabled;
		ModeToggleSound.playCombatMode(client, player, enabled);
		if (!enabled) {
			target = null;
			CombatBeacon.stop();
			client.getNarrator().saySystemNow(Component.translatable("united_minecraft.narrate.combat_mode_off"));
			return;
		}

		if (isBeaconStyle()) {
			// Beacon style never touches the camera or movement, so there is nothing for it to
			// cancel - the Scanner lock, Build Mode and the auto-navigate modes all keep running.
			target = findNearestHostile(player, player.getEyePosition());
			client.getNarrator().saySystemNow(Component.translatable("united_minecraft.narrate.combat_mode_on")
					.append(Component.literal(" "))
					.append(target != null
							? Component.translatable("united_minecraft.narrate.combat_beacon_target", target.getDisplayName())
							: Component.translatable("united_minecraft.narrate.scanner_empty")));
			return;
		}
		if (BuildModeController.isActive()) {
			BuildModeController.toggle(client, player);
		}
		ScannerController.cancelLock();
		// This key is GLOBAL context, so it fires while one of the auto-navigate modes is
		// already running - but all of those sit above Combat Mode in the tick handler's
		// rotation-owner chain, so tick() below would simply never run and the mode would sit
		// silently "on" until the walk happened to end. Cancelling them makes the toggle mean
		// what it says, matching how WaterExitController#start already cancels Auto-Walk.
		AutoWalkController.cancel(client, player);
		WaterExitController.cancel(client, player);

		target = findNearestHostile(player, player.getEyePosition());
		Component message = Component.translatable("united_minecraft.narrate.combat_mode_on")
				.append(Component.literal(" "))
				.append(target != null
						? Component.translatable("united_minecraft.narrate.scanner_lock_started", target.getDisplayName())
						: Component.translatable("united_minecraft.narrate.scanner_empty"));
		client.getNarrator().saySystemNow(message);
		AngleAssistController.disable(client);
	}

	/** Lock On style: pick the nearest threat and aim the camera at it. */
	public static void tick(Minecraft client, LocalPlayer player) {
		updateTarget(client, player);
		if (target != null) {
			CameraUtil.aimAtEntity(player, target);
		}
	}

	/**
	 * Beacon style: pick the nearest threat and sound off toward it, leaving the camera alone.
	 * Called every tick no matter what else owns rotation (like {@link MapBeaconController}), and
	 * also what silences the beacon again once Combat Mode is off or has switched to Lock On.
	 */
	public static void tickBeacon(Minecraft client, LocalPlayer player) {
		if (BowBeaconController.isGuiding()) {
			// A drawn bow's own beacon has the speakers; this one takes over again when it ends.
			return;
		}
		if (!enabled || !isBeaconStyle()) {
			CombatBeacon.stop();
			return;
		}
		updateTarget(client, player);
		CombatBeacon.tick(client, player, target);
	}

	private static void updateTarget(Minecraft client, LocalPlayer player) {
		boolean beacon = isBeaconStyle();
		boolean hadTarget = target != null;

		// Also releases an Enderman target that's calmed back down since being locked onto -
		// no sense continuing to stare (and risk re-provoking it) once it's not actually mad
		// anymore.
		if (target != null && (!target.isAlive() || target.level() != player.level() || isCalmNeutral(target))) {
			target = null;
		}

		Vec3 eye = player.getEyePosition();
		Entity nearest = findNearestHostile(player, eye);
		if (nearest != null && shouldSwitchTo(eye, nearest)) {
			target = nearest;
			client.getNarrator().saySystemNow(Component.translatable(
					beacon ? "united_minecraft.narrate.combat_beacon_target" : "united_minecraft.narrate.scanner_lock_started",
					target.getDisplayName()));
		} else if (hadTarget && target == null) {
			// The old target died, left, or calmed down and nothing else in range took its
			// place - silence here would be indistinguishable from Combat Mode just not having
			// found a new threat yet, when actually the fight it was tracking just ended. Only
			// reached when nearest is null: shouldSwitchTo unconditionally accepts any candidate
			// once target is already null, so a real nearest would already have been picked up
			// by the branch above.
			client.getNarrator().saySystemNow(Component.translatable(
					beacon ? "united_minecraft.narrate.combat_beacon_lost" : "united_minecraft.narrate.scanner_lock_lost"));
		}
	}

	/**
	 * Plays an audio cue the moment the weapon's attack-strength meter (the cooldown that
	 * scales down damage on an early swing) refills to full - edge-triggered off {@link
	 * #attackReadyLastTick}, same pattern as this mod's other ambient narration. Runs every
	 * tick regardless of whether Combat Mode is active, since {@link
	 * UnitedMinecraftConfig.CombatCueMode#ALWAYS} needs to track it outside Combat Mode too.
	 */
	public static void tickAttackCue(Minecraft client, LocalPlayer player) {
		UnitedMinecraftConfig.CombatCueMode mode = UnitedMinecraftConfig.get().combatCueMode;
		boolean shouldTrack = mode == UnitedMinecraftConfig.CombatCueMode.ALWAYS
				|| (mode == UnitedMinecraftConfig.CombatCueMode.COMBAT_MODE_ONLY && enabled);
		if (!shouldTrack) {
			// Resync so flipping the setting/entering Combat Mode mid-cooldown doesn't fire a
			// stale "just became ready" cue for a refill that already happened while untracked.
			attackReadyLastTick = true;
			return;
		}
		boolean ready = player.getAttackStrengthScale(1.0f) >= 1.0f;
		if (ready && !attackReadyLastTick) {
			playAttackReadyCue(client, player);
		}
		attackReadyLastTick = ready;
	}

	private static void playAttackReadyCue(Minecraft client, LocalPlayer player) {
		RandomSource random = player.getRandom();
		Vec3 pos = player.position();
		client.getSoundManager().play(new SimpleSoundInstance(
				SoundEvents.NOTE_BLOCK_XYLOPHONE.value(), SoundSource.MASTER, CueVolume.scale(0.5f), 1.4f, random, pos.x(), pos.y(), pos.z()));
	}

	private static boolean shouldSwitchTo(Vec3 eye, Entity candidate) {
		if (target == null) {
			return true;
		}
		return Math.sqrt(distanceSq(eye, candidate)) + SWITCH_MARGIN < Math.sqrt(distanceSq(eye, target));
	}

	private static Entity findNearestHostile(LocalPlayer player, Vec3 eye) {
		AABB box = player.getBoundingBox().inflate(SCAN_RANGE);
		Entity nearest = null;
		double nearestDistSq = SCAN_RANGE * SCAN_RANGE;
		long now = player.level().getGameTime();
		piglinLastAggressive.values().removeIf(seen -> now - seen > PIGLIN_ANGER_MEMORY_TICKS);
		for (Entity entity : player.level().getEntities(player, box, e -> e.isAlive() && e instanceof Enemy && !isCalmNeutral(e))) {
			double distSq = distanceSq(eye, entity);
			if (distSq <= nearestDistSq) {
				nearest = entity;
				nearestDistSq = distSq;
			}
		}
		return nearest;
	}

	/**
	 * True for an Enderman that hasn't actually turned hostile yet - {@code isCreepy()} is
	 * vanilla's own synced "screaming/angry" flag, the same one that drives its eye-glow and
	 * scream sound, so it's already available client-side with no server cooperation needed.
	 * Locking onto (and thus staring at) a calm Enderman is exactly what provokes it in the
	 * first place, so Combat Mode should never volunteer one as a target on its own - if it's
	 * already angry at you for some other reason, though, there's no more provoking left to do.
	 */
	private static boolean isCalmEnderman(Entity entity) {
		return entity instanceof Enderman enderMan && !enderMan.isCreepy();
	}

	/**
	 * True for a mob that counts as {@link Enemy} but only fights once provoked, and hasn't been:
	 * a calm Enderman (see {@link #isCalmEnderman}), or a calm zombified piglin. Hitting one of
	 * those turns every zombified piglin nearby against you, so Combat Mode must never pick one
	 * that isn't already angry.
	 *
	 * <p>A zombified piglin's anger itself is server-only, but vanilla syncs the {@link
	 * net.minecraft.world.entity.Mob#isAggressive} flag its attack goal sets while chasing and
	 * swinging (it's what raises its arms), so this works the same on any server, with or without
	 * the mod installed there.
	 */
	static boolean isCalmNeutral(Entity entity) {
		if (isCalmEnderman(entity)) {
			return true;
		}
		if (!(entity instanceof ZombifiedPiglin piglin)) {
			return false;
		}
		long now = piglin.level().getGameTime();
		if (piglin.isAggressive()) {
			piglinLastAggressive.put(piglin.getId(), now);
			return false;
		}
		Long seen = piglinLastAggressive.get(piglin.getId());
		return seen == null || now - seen > PIGLIN_ANGER_MEMORY_TICKS;
	}

	private static double distanceSq(Vec3 eye, Entity entity) {
		return eye.distanceToSqr(entity.getBoundingBox().getCenter());
	}
}
