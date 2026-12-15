package com.nibblenerds.unitedminecraft.client.combat;

import java.util.Optional;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Flies an arrow from where the player is looking, with the real launch speed, gravity and drag,
 * against a target moving along its current velocity, to say what the shot would do. Shared by
 * {@link BowBeaconController}, whose lock tone is this, and {@link BlockedShotCue}, which warns
 * when a lock-on is aimed at a target something solid is in front of.
 */
final class ShotSimulator {
	private static final int MAX_FLIGHT_TICKS = 100;
	private static final double PROJECTILE_GRAVITY = 0.05;
	private static final double PROJECTILE_DRAG = 0.99;

	/** How a simulated shot ends. */
	enum Shot {
		HIT, STOPPED_BY_BLOCK, MISSED
	}

	private ShotSimulator() {
	}

	/**
	 * The target's box is grown by {@code margin} and moved along {@code velocity} each tick
	 * alongside the arrow. With {@code ignoreBlocks} nothing solid stops the arrow, which tells a
	 * shot something is blocking from one that would have missed anyway.
	 */
	static Shot fly(LocalPlayer player, Entity target, Vec3 velocity, double speed, double margin, boolean ignoreBlocks) {
		Level level = player.level();
		Vec3 position = player.getEyePosition();
		Vec3 motion = player.getLookAngle().scale(speed);
		AABB box = target.getBoundingBox().inflate(margin);
		for (int tick = 0; tick < MAX_FLIGHT_TICKS; tick++) {
			Vec3 next = position.add(motion);
			AABB movedBox = box.move(velocity.scale(tick + 1));
			Optional<Vec3> entityHit = movedBox.clip(position, next);
			BlockHitResult blockHit = ignoreBlocks ? null
					: level.clip(new ClipContext(position, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
			boolean blocked = blockHit != null && blockHit.getType() != HitResult.Type.MISS;
			if (entityHit.isPresent()) {
				// Hit the target unless a block is in the way first on this same step.
				boolean hit = !blocked || position.distanceToSqr(entityHit.get()) <= position.distanceToSqr(blockHit.getLocation());
				return hit ? Shot.HIT : Shot.STOPPED_BY_BLOCK;
			}
			if (blocked) {
				return Shot.STOPPED_BY_BLOCK;
			}
			position = next;
			motion = new Vec3(motion.x * PROJECTILE_DRAG, motion.y * PROJECTILE_DRAG - PROJECTILE_GRAVITY, motion.z * PROJECTILE_DRAG);
		}
		return Shot.MISSED;
	}
}
