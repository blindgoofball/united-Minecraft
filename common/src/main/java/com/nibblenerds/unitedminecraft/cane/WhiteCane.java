package com.nibblenerds.unitedminecraft.cane;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundHurtAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.sounds.BlockSoundSet;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * An easter egg, deliberately left out of the documentation: a stick renamed "white cane"
 * becomes one. It taps the ground ahead as its holder walks (or on use), with the sound of
 * whatever it meets and a thud over a drop, and hitting a player with it trips them. Holding
 * it blinds you.
 *
 * <p>Entirely server side - neither the holder nor the person tripped needs the mod. Each
 * loader calls {@link #tick}, {@link #onUse}, {@link #onAttack} and {@link #clear}.
 */
public final class WhiteCane {
	private static final String NAME = "white cane";
	/** Blocks walked between one tap and the next. */
	private static final double STRIDE = 1.6;
	/** Further than this in one tick is a teleport, not walking. */
	private static final double MAX_STEP = 2.0;
	/** How far to either side the tip swings, alternating like a real cane's sweep. */
	private static final double SWEEP = 0.4;
	private static final int USE_COOLDOWN_TICKS = 5;
	private static final int TRIP_TICKS = 40;
	/** How long after getting up before the same player can be tripped again. */
	private static final int RECOVERY_TICKS = 100;
	private static final int TRIP_SLOWNESS = 4;
	/** The view starts clearing in an effect's last second, so it is topped up before then. */
	private static final int BLINDNESS_TICKS = 60;
	private static final int BLINDNESS_REFRESH_TICKS = 40;

	private static final Map<UUID, Holder> holders = new HashMap<>();
	private static final Map<UUID, Trip> trips = new HashMap<>();
	/** Server tick until which each recently tripped player can't be tripped again. */
	private static final Map<UUID, Integer> recovering = new HashMap<>();

	private WhiteCane() {
	}

	private static final class Holder {
		private Vec3 last;
		private double walked;
		private boolean leftNext;
		private int nextUse;
	}

	private static final class Trip {
		private final int until;
		private ServerLevel level;
		/** Blocks faked over the tripped player's head, on their client only. */
		private List<BlockPos> ceiling = List.of();

		private Trip(int until, ServerLevel level) {
			this.until = until;
			this.level = level;
		}
	}

	static boolean isCaneName(String name) {
		return name.strip().equalsIgnoreCase(NAME);
	}

	private static boolean isCane(ItemStack stack) {
		if (!stack.is(Items.STICK)) {
			return false;
		}
		Component name = stack.get(DataComponents.CUSTOM_NAME);
		return name != null && isCaneName(name.getString());
	}

	/** Gives a held cane the look of a white rod, and takes it back from a stick renamed again. */
	private static void restyle(ItemStack stack) {
		if (!stack.is(Items.STICK)) {
			return;
		}
		var rod = Items.END_ROD.components().get(DataComponents.ITEM_MODEL);
		var current = stack.get(DataComponents.ITEM_MODEL);
		if (isCane(stack)) {
			if (!rod.equals(current)) {
				stack.set(DataComponents.ITEM_MODEL, rod);
			}
		} else if (rod.equals(current)) {
			stack.set(DataComponents.ITEM_MODEL, Items.STICK.components().get(DataComponents.ITEM_MODEL));
		}
	}

	/** Call at the end of every server tick. */
	public static void tick(MinecraftServer server) {
		int now = server.getTickCount();
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			InteractionHand hand = null;
			for (InteractionHand candidate : InteractionHand.values()) {
				ItemStack stack = player.getItemInHand(candidate);
				restyle(stack);
				if (hand == null && isCane(stack)) {
					hand = candidate;
				}
			}
			if (hand != null && !player.isSpectator()) {
				blind(player);
			}
			if (hand == null || trips.containsKey(player.getUUID())) {
				holders.remove(player.getUUID());
				continue;
			}
			walk(player, hand, holders.computeIfAbsent(player.getUUID(), id -> new Holder()));
		}
		tickTrips(server, now);
		holders.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);
	}

	/** Blind for as long as the cane is held; it wears off within seconds of putting it away. */
	private static void blind(ServerPlayer player) {
		MobEffectInstance current = player.getEffect(MobEffects.BLINDNESS);
		if (current == null || current.endsWithin(BLINDNESS_REFRESH_TICKS)) {
			player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, BLINDNESS_TICKS, 0, false, false, false));
		}
	}

	private static void walk(ServerPlayer player, InteractionHand hand, Holder holder) {
		Vec3 position = player.position();
		Vec3 last = holder.last;
		holder.last = position;
		if (last == null || !player.onGround() || player.isPassenger() || player.isSwimming() || player.isSpectator()) {
			return;
		}
		double step = Math.hypot(position.x - last.x, position.z - last.z);
		if (step > MAX_STEP) {
			return;
		}
		holder.walked += step;
		if (holder.walked >= STRIDE) {
			holder.walked = 0;
			tap(player, holder);
			ItemStack stack = player.getItemInHand(hand);
			player.swing(hand, stack.getAttackAnimation(), true);
		}
	}

	/** The holder used the item: tap where they are facing, walking or not. */
	public static void onUse(ServerPlayer player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (!isCane(stack) || player.isSpectator() || trips.containsKey(player.getUUID())) {
			return;
		}
		int now = player.level().getServer().getTickCount();
		Holder holder = holders.computeIfAbsent(player.getUUID(), id -> new Holder());
		if (now < holder.nextUse) {
			return;
		}
		holder.nextUse = now + USE_COOLDOWN_TICKS;
		tap(player, holder);
		player.swing(hand, stack.getInteractAnimation(), true);
	}

	/** Sends the tip out one block and then two, and sounds the first thing that isn't level ground. */
	private static void tap(ServerPlayer player, Holder holder) {
		double yaw = Math.toRadians(player.getYRot());
		double forwardX = -Math.sin(yaw);
		double forwardZ = Math.cos(yaw);
		double side = holder.leftNext ? SWEEP : -SWEEP;
		holder.leftNext = !holder.leftNext;
		ServerLevel level = player.level();
		double feet = player.getY();
		for (int distance = 1; distance <= 2; distance++) {
			// (forwardZ, -forwardX) points to the walker's left.
			double x = player.getX() + forwardX * distance + forwardZ * side;
			double z = player.getZ() + forwardZ * distance - forwardX * side;
			BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, feet, z);
			CaneProbe.Reading reading = CaneProbe.read(feet, y -> cell(level, pos.setY(y)));
			if (reading.kind() != CaneProbe.Kind.GROUND || distance == 2) {
				sound(level, pos.setY(reading.y()).immutable(), x, z, reading.kind());
				return;
			}
		}
	}

	private static CaneProbe.Cell cell(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		VoxelShape shape = state.getCollisionShape(level, pos);
		FluidState fluid = state.getFluidState();
		CaneProbe.Liquid liquid = fluid.isEmpty() ? CaneProbe.Liquid.NONE
				: fluid.is(FluidTags.LAVA) ? CaneProbe.Liquid.LAVA : CaneProbe.Liquid.WATER;
		if (shape.isEmpty()) {
			return liquid == CaneProbe.Liquid.NONE ? CaneProbe.Cell.AIR : new CaneProbe.Cell(0, 0, liquid);
		}
		AABB bounds = shape.bounds();
		return new CaneProbe.Cell(bounds.minY, bounds.maxY, liquid);
	}

	/** Heard by everyone nearby, from the spot the tip landed. */
	private static void sound(ServerLevel level, BlockPos pos, double x, double z, CaneProbe.Kind kind) {
		double y = pos.getY() + 0.5;
		switch (kind) {
			case DROP -> play(level, x, y, z, SoundEvents.NOTE_BLOCK_BASEDRUM.value(), 1.0F, 0.6F);
			case WATER -> play(level, x, y, z, SoundEvents.GENERIC_SPLASH, 0.3F, 1.4F);
			case LAVA -> play(level, x, y, z, SoundEvents.LAVA_POP, 1.0F, 1.0F);
			case GROUND, WALL -> {
				BlockSoundSet sounds = level.getBlockState(pos).getSounds(level);
				// Higher for the ground, lower for something in the way, so the two can be told apart.
				float pitch = sounds.pitch() * (kind == CaneProbe.Kind.WALL ? 0.7F : 1.3F);
				sounds.hitSound().or(sounds::stepSound)
						.ifPresent(event -> play(level, x, y, z, event.value(), 0.8F, pitch));
			}
		}
	}

	private static void play(ServerLevel level, double x, double y, double z, SoundEvent sound, float volume, float pitch) {
		level.playSound(null, x, y, z, sound, SoundSource.PLAYERS, volume, pitch);
	}

	/**
	 * A hit with the cane on another player: no damage, just a thock and a fall.
	 *
	 * @return whether this was a cane hit, so the ordinary attack should be cancelled
	 */
	public static boolean onAttack(ServerPlayer attacker, ServerPlayer victim) {
		if (attacker.isSpectator() || !isCane(attacker.getMainHandItem())) {
			return false;
		}
		ServerLevel level = victim.level();
		play(level, victim.getX(), victim.getY() + 0.3, victim.getZ(), SoundEvents.ARMOR_STAND_HIT, 1.0F, 0.8F);
		int now = level.getServer().getTickCount();
		if (trips.containsKey(victim.getUUID()) || victim.isPassenger() || victim.isSwimming() || victim.isSleeping() || victim.isFallFlying()
				|| victim.getAbilities().flying || victim.isSpectator() || isRecovering(victim.getUUID(), now)) {
			return true;
		}
		trips.put(victim.getUUID(), new Trip(now + TRIP_TICKS, level));
		recovering.put(victim.getUUID(), now + TRIP_TICKS + RECOVERY_TICKS);
		victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, TRIP_TICKS, TRIP_SLOWNESS, false, false, false));
		victim.connection.send(new ClientboundHurtAnimationPacket(victim));
		play(level, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.PLAYER_SMALL_FALL, 1.0F, 1.0F);
		victim.sendOverlayMessage(Component.translatableWithFallback("united_minecraft.narrate.tripped",
				"%s tripped you with a white cane", attacker.getDisplayName()));
		return true;
	}

	private static boolean isRecovering(UUID id, int now) {
		Integer until = recovering.get(id);
		return until != null && now < until;
	}

	/** Whether the server should hold this player in the crawling pose - see the pose mixin. */
	public static boolean isTripped(UUID id) {
		return trips.containsKey(id);
	}

	/**
	 * A player's own client decides their pose from the space around it, so the only way to lay
	 * down someone without the mod is to show their client a ceiling: an invisible barrier just
	 * above crawling height, which only they are told about and which the world never contains.
	 */
	private static void tickTrips(MinecraftServer server, int now) {
		var iterator = trips.entrySet().iterator();
		while (iterator.hasNext()) {
			var entry = iterator.next();
			Trip trip = entry.getValue();
			ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
			if (player == null) {
				iterator.remove();
				continue;
			}
			if (now >= trip.until || !player.isAlive() || player.level() != trip.level || player.isPassenger()) {
				// A player who changed level has been sent fresh chunks, with nothing to undo.
				if (player.level() == trip.level) {
					restore(player, trip.level, trip.ceiling, List.of());
				}
				iterator.remove();
				continue;
			}
			AABB box = player.getBoundingBox();
			int y = (int) Math.ceil(player.getY() + 0.6);
			List<BlockPos> ceiling = new ArrayList<>();
			for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, y, box.minZ),
					BlockPos.containing(box.maxX, y, box.maxZ))) {
				if (trip.level.getBlockState(pos).getCollisionShape(trip.level, pos).isEmpty()) {
					ceiling.add(pos.immutable());
				}
			}
			restore(player, trip.level, trip.ceiling, ceiling);
			// Sent every tick, so a real block update there can't let them stand up early.
			for (BlockPos pos : ceiling) {
				player.connection.send(new ClientboundBlockUpdatePacket(pos, Blocks.BARRIER.defaultBlockState()));
			}
			trip.ceiling = ceiling;
		}
		recovering.values().removeIf(until -> now >= until);
	}

	/** Shows the player the real blocks again wherever a faked one is no longer wanted. */
	private static void restore(ServerPlayer player, ServerLevel level, List<BlockPos> faked, List<BlockPos> keep) {
		for (BlockPos pos : faked) {
			if (!keep.contains(pos)) {
				player.connection.send(new ClientboundBlockUpdatePacket(level, pos));
			}
		}
	}

	/** Forgets everyone - on server stop. */
	public static void clear() {
		holders.clear();
		trips.clear();
		recovering.clear();
	}
}
