package com.nibblenerds.unitedminecraft.client;

import com.nibblenerds.unitedminecraft.client.combat.HostileRadarController;
import com.nibblenerds.unitedminecraft.client.scanner.ScannerController;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.nibblenerds.unitedminecraft.client.combat.BlockedShotCue;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Shared "snap the player's look direction at a point" math, used by build mode and the scanner. */
public final class CameraUtil {
	// Matches AbstractArrow's own per-tick physics (getDefaultGravity/getAirDrag) - position
	// advances by the current velocity, then velocity is scaled by drag and gravity is
	// subtracted from its vertical component, in that order, every tick.
	private static final double PROJECTILE_GRAVITY = 0.05;
	private static final double PROJECTILE_DRAG = 0.99;
	private static final int MAX_SIMULATION_TICKS = 140;
	private static final int BISECTION_STEPS = 40;

	// Ordered every 45 degrees starting at compass bearing 0 (north), matching the same
	// north=0 convention AccessibilityTickHandler's bearing narration uses.
	private static final String[] COMPASS_DIRECTION_KEYS = {
			"united_minecraft.direction.north",
			"united_minecraft.direction.northeast",
			"united_minecraft.direction.east",
			"united_minecraft.direction.southeast",
			"united_minecraft.direction.south",
			"united_minecraft.direction.southwest",
			"united_minecraft.direction.west",
			"united_minecraft.direction.northwest",
	};

	private CameraUtil() {
	}

	public static void aimAt(LocalPlayer player, Vec3 target) {
		Vec3 eye = player.getEyePosition();
		double dx = target.x() - eye.x();
		double dy = target.y() - eye.y();
		double dz = target.z() - eye.z();
		double horizontalDistance = Math.sqrt(dx * dx + dz * dz);

		// Inverse of Entity.calculateViewVector: x = -sin(yaw)*cos(pitch), y = -sin(pitch), z = cos(yaw)*cos(pitch).
		float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
		float pitch = (float) Math.toDegrees(Math.atan2(-dy, horizontalDistance));

		player.setYRot(yaw);
		player.setXRot(pitch);
		player.setOldRot();
		player.setYHeadRot(yaw);
	}

	/**
	 * A point on {@code pos} that the player's crosshair actually lands on when aimed at it - what
	 * aiming at a block needs, since the crosshair stops at the first thing in the way and pointing
	 * at a block's centre doesn't guarantee that thing is the block.
	 *
	 * <p>The case that matters most is a column: standing beside a tree trunk, the line from the
	 * eyes down to the bottom log's centre crosses into the trunk's column above that log -
	 * typically a block up, inside the log above it - so the crosshair lands on the second log
	 * and the bottom one never gets chopped. The middle of the bottom log's near face can't be
	 * reached through the log above, because the line only enters the column at that face.
	 *
	 * <p>Tries the shape's centre first (unchanged for everything that worked already - see
	 * {@link BlockShapes#centreOf}), then the centres of the faces turned toward the player, most
	 * squarely facing first, keeping the first one the crosshair's own raycast lands on. Falls back
	 * to the centre when none does (something solid fully in the way).
	 */
	public static Vec3 aimPointOn(LocalPlayer player, BlockPos pos) {
		Level level = player.level();
		VoxelShape shape = level.getBlockState(pos).getShape(level, pos);
		Vec3 eye = player.getEyePosition();
		Vec3 centre = BlockShapes.centreOf(shape, pos);
		if (shape.isEmpty() || crosshairLandsOn(player, eye, centre, pos)) {
			return centre;
		}

		Vec3 towardEye = eye.subtract(centre).normalize();
		List<Direction> faces = new ArrayList<>();
		for (Direction face : Direction.values()) {
			if (face.getUnitVec3().dot(towardEye) > 0.0) {
				faces.add(face);
			}
		}
		faces.sort(Comparator.comparingDouble(face -> -face.getUnitVec3().dot(towardEye)));
		for (Direction face : faces) {
			Vec3 point = BlockShapes.centreOfFace(shape, pos, face);
			if (crosshairLandsOn(player, eye, point, pos)) {
				return point;
			}
		}
		return centre;
	}

	/**
	 * Whether looking from {@code eye} toward {@code point} puts the crosshair on {@code pos} - the
	 * same outline raycast vanilla's own block picking uses, carried a little past the point so a
	 * point exactly on a face isn't lost to rounding.
	 */
	private static boolean crosshairLandsOn(LocalPlayer player, Vec3 eye, Vec3 point, BlockPos pos) {
		Vec3 direction = point.subtract(eye);
		Vec3 end = point.add(direction.normalize().scale(0.5));
		BlockHitResult hit = player.level().clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
		return hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(pos);
	}

	/**
	 * Like {@link #aimAt}, but solves for the launch pitch a real arrow (at {@code projectileSpeed}
	 * blocks/tick, matching {@code BowItem}'s own draw-power formula) needs to actually arc onto
	 * the target, instead of just pointing straight at it - which under-shoots anything beyond
	 * point-blank range, since gravity pulls the real arrow down along the way.
	 */
	public static void aimBallisticAt(LocalPlayer player, Vec3 target, double projectileSpeed) {
		BallisticAim aim = ballisticAim(player.getEyePosition(), target, projectileSpeed);
		player.setYRot(aim.yaw());
		player.setXRot(aim.pitch());
		player.setOldRot();
		player.setYHeadRot(aim.yaw());
	}

	/**
	 * Where to point (vanilla yaw/pitch, degrees) to land a projectile at {@code speed} on a point,
	 * and whether that arc really gets there - false when the projectile is too slow to cover the
	 * distance at any angle, in which case the angles are just the straight line.
	 */
	public record BallisticAim(float yaw, float pitch, boolean reachable) {
	}

	/** The look direction that arcs a projectile onto {@code target}, without moving the camera - see {@link #aimBallisticAt}. */
	public static BallisticAim ballisticAim(Vec3 eye, Vec3 target, double projectileSpeed) {
		double dx = target.x() - eye.x();
		double dy = target.y() - eye.y();
		double dz = target.z() - eye.z();
		double horizontalDistance = Math.sqrt(dx * dx + dz * dz);

		float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
		if (horizontalDistance <= 1.0e-3) {
			return new BallisticAim(yaw, (float) Math.toDegrees(Math.atan2(-dy, horizontalDistance)), false);
		}
		float pitch = solveBallisticPitch(horizontalDistance, dy, projectileSpeed);
		double reached = heightAtDistance(pitch, projectileSpeed, horizontalDistance);
		return new BallisticAim(yaw, pitch, Double.isFinite(reached) && Math.abs(reached - dy) <= REACH_TOLERANCE_BLOCKS);
	}

	/** How far off in height the solved arc may land and still count as reaching the target. */
	private static final double REACH_TOLERANCE_BLOCKS = 0.75;

	/**
	 * Aims at an entity the way any lock-on feature (Scanner, Combat Mode) wants to: a flat
	 * look normally, or - while a bow is being drawn, a crossbow is loaded, or a trident is
	 * being held back for a throw - a real ballistic arc instead, continuously matching the
	 * projectile's actual launch speed (for a bow, however far the draw has progressed).
	 */
	public static void aimAtEntity(LocalPlayer player, Entity target) {
		Vec3 center = target.getBoundingBox().getCenter();
		double speed = launchSpeed(player);
		if (speed > 0.0) {
			aimBallisticAt(player, center, speed);
			BlockedShotCue.check(player, target, speed);
		} else {
			BlockedShotCue.reset();
			aimAt(player, center);
		}
	}

	// Launch speeds in blocks/tick, read from the game: a trident is always thrown at 2.5
	// (TridentItem.PROJECTILE_SHOOT_POWER), a crossbow fires an arrow at 3.15 and a firework
	// rocket at 1.6 regardless of any charge.
	private static final double TRIDENT_SPEED = 2.5;
	private static final double CROSSBOW_ARROW_SPEED = 3.15;

	/**
	 * How fast the projectile the player is about to release would leave, or 0 when there is
	 * nothing to solve an arc for yet (plain aim is the right fallback then):
	 * <ul>
	 * <li>A bow scales with how far it is drawn. Below BowItem's own 0.1 firing threshold there
	 * is not enough draw speed to solve a sane arc from, and a barely-started draw would snap
	 * the pitch to a wild extreme.
	 * <li>A crossbow is a fixed speed once loaded and fires the instant it is used, so it counts
	 * whenever a loaded one is held. A firework rocket flies under its own rules, so it is left
	 * to plain aim.
	 * <li>A trident is thrown on release after being held back, so it counts while that hold is
	 * in progress. A Riptide trident launches the player instead of being thrown, so it never
	 * counts.
	 * </ul>
	 */
	public static double launchSpeed(LocalPlayer player) {
		float drawPower = drawingBowPower(player);
		if (drawPower >= 0.1f) {
			return drawPower * 3.0f;
		}
		if (player.isUsingItem() && player.getUseItem().getItem() instanceof TridentItem) {
			return EnchantmentHelper.getTridentSpinAttackStrength(player.getUseItem(), player) > 0.0f ? 0.0 : TRIDENT_SPEED;
		}
		ItemStack crossbow = loadedCrossbow(player);
		if (crossbow != null) {
			ChargedProjectiles loaded = crossbow.get(DataComponents.CHARGED_PROJECTILES);
			return loaded != null && !loaded.contains(Items.FIREWORK_ROCKET) ? CROSSBOW_ARROW_SPEED : 0.0;
		}
		return 0.0;
	}

	/**
	 * The loaded crossbow the player would fire, or null. The main hand's wins; an off-hand one
	 * only counts while the main hand is empty, so a loaded crossbow carried in the off-hand
	 * doesn't bend the aim while the player is fighting with a sword.
	 */
	private static ItemStack loadedCrossbow(LocalPlayer player) {
		ItemStack main = player.getMainHandItem();
		if (main.getItem() instanceof CrossbowItem && CrossbowItem.isCharged(main)) {
			return main;
		}
		ItemStack off = player.getOffhandItem();
		if (main.isEmpty() && off.getItem() instanceof CrossbowItem && CrossbowItem.isCharged(off)) {
			return off;
		}
		return null;
	}

	/** Current bow draw power (0..1, matching {@link BowItem#getPowerForTime}), or 0 if not drawing a bow. */
	private static float drawingBowPower(LocalPlayer player) {
		if (!player.isUsingItem() || !(player.getUseItem().getItem() instanceof BowItem)) {
			return 0.0f;
		}
		return BowItem.getPowerForTime(player.getTicksUsingItem());
	}

	/**
	 * Binary search for the launch pitch (degrees, vanilla convention: negative = up) whose
	 * simulated arc passes through {@code heightDiff} at {@code horizontalDistance}. A steeper
	 * (more negative/upward) pitch always arrives higher at that distance than a flatter one, so
	 * the simulated height is monotonic in pitch across a sane range, which is all bisection needs.
	 */
	private static float solveBallisticPitch(double horizontalDistance, double heightDiff, double speed) {
		double low = -80.0;
		double high = 80.0;
		boolean reachable = false;
		for (int i = 0; i < BISECTION_STEPS; i++) {
			double mid = (low + high) / 2.0;
			double h = heightAtDistance(mid, speed, horizontalDistance);
			if (Double.isFinite(h)) {
				reachable = true;
				if (h > heightDiff) {
					low = mid;
				} else {
					high = mid;
				}
			} else {
				// Steep angle couldn't cover the horizontal distance; try flatter angles
				high = mid;
			}
		}
		if (!reachable) {
			return (float) Math.toDegrees(Math.atan2(-heightDiff, horizontalDistance));
		}
		return (float) ((low + high) / 2.0);
	}

	/**
	 * Simulates a projectile launched at {@code pitchDegrees}/{@code speed} and returns its
	 * height once it's first travelled {@code horizontalDistance}, interpolated between the two
	 * surrounding ticks - or {@link Double#NEGATIVE_INFINITY} if it never covers that much
	 * ground (an overly steep angle, or too little draw speed).
	 */
	private static double heightAtDistance(double pitchDegrees, double speed, double horizontalDistance) {
		double pitch = Math.toRadians(pitchDegrees);
		double vy = -Math.sin(pitch) * speed;
		double vxz = Math.cos(pitch) * speed;
		double x = 0.0;
		double y = 0.0;
		for (int tick = 0; tick < MAX_SIMULATION_TICKS; tick++) {
			double nextX = x + vxz;
			double nextY = y + vy;
			if (nextX >= horizontalDistance) {
				double fraction = nextX > x ? (horizontalDistance - x) / (nextX - x) : 1.0;
				return y + (nextY - y) * fraction;
			}
			x = nextX;
			y = nextY;
			vxz *= PROJECTILE_DRAG;
			vy = vy * PROJECTILE_DRAG - PROJECTILE_GRAVITY;
		}
		return Double.NEGATIVE_INFINITY;
	}

	/** The compass direction (north/southeast/etc.) of {@code to} as seen from {@code from}, ignoring height. */
	public static Component compassDirectionTo(Vec3 from, Vec3 to) {
		double dx = to.x() - from.x();
		double dz = to.z() - from.z();
		// Same yaw formula aimAt uses, then the same yaw-to-compass-bearing shift
		// AccessibilityTickHandler.narrateBearing uses (Minecraft yaw 0 = south).
		float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
		int bearing = Math.floorMod(Math.round(yaw) + 180, 360);
		int octant = Math.floorMod(Math.round(bearing / 45.0f), 8);
		return Component.translatable(COMPASS_DIRECTION_KEYS[octant]);
	}

	// Beyond this many blocks of vertical separation, above/below is narrated alongside the
	// compass heading - shared by the Scanner and both radars (Mining, Hostile) rather than
	// each keeping its own copy of this threshold and wording.
	private static final double VERTICAL_DIRECTION_THRESHOLD = 5.0;

	/** Null when {@code to} is within the normal vertical range of {@code from} for a plain compass heading to suffice. */
	public static Component verticalDirectionTo(Vec3 from, Vec3 to) {
		double dy = to.y() - from.y();
		if (Math.abs(dy) <= VERTICAL_DIRECTION_THRESHOLD) {
			return null;
		}
		int blocks = (int) Math.round(Math.abs(dy));
		Component word = Component.translatable(dy > 0
				? "united_minecraft.direction.above"
				: "united_minecraft.direction.below");
		return Component.translatable("united_minecraft.narrate.scanner_vertical", word, blocks);
	}

	/**
	 * {@link #compassDirectionTo} plus {@link #verticalDirectionTo} folded in when it applies -
	 * the combined "direction" fragment {@link ScannerController}, {@link HostileRadarController},
	 * and {@link MiningRadarController} all narrate alongside a distance.
	 */
	public static Component fullDirectionTo(Vec3 from, Vec3 to) {
		Component direction = compassDirectionTo(from, to);
		Component vertical = verticalDirectionTo(from, to);
		return vertical == null ? direction : direction.copy().append(Component.literal(", ")).append(vertical);
	}
}
