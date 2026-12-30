package com.nibblenerds.unitedminecraft.client.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class MaceCueTest {
	private static final double GRAVITY = 0.08;
	/** A zombie-sized mob standing on a floor at y = 0. */
	private static final AABB MOB = new AABB(-0.3, 0.0, -0.3, 0.3, 1.95, 0.3);

	/** Ticks until a smash for a player at rest {@code height} above the floor, {@code aside} blocks off the mob. */
	private static int ticksFrom(double height, double aside) {
		AABB box = new AABB(aside - 0.3, height, -0.3, aside + 0.3, height + 1.8, 0.3);
		return MaceCueController.ticksUntilSmash(box, new Vec3(aside, height + 1.62, 0.0), Vec3.ZERO, GRAVITY, 0.0,
				MOB, Vec3.ZERO, 2.9, moved -> moved.minY < 0.0);
	}

	@Test
	void longerFallsTakeLonger() {
		int ten = ticksFrom(10.0, 0.0);
		int twenty = ticksFrom(20.0, 0.0);
		assertTrue(ten > 0);
		assertTrue(twenty > ten);
	}

	@Test
	void noSmashWhenTooLowToFallFarEnough() {
		assertEquals(-1, ticksFrom(1.0, 0.0));
	}

	@Test
	void noSmashWhenFallingPastOutOfReach() {
		assertEquals(-1, ticksFrom(10.0, 8.0));
	}

	@Test
	void alreadyInReachIsNow() {
		AABB box = new AABB(-0.3, 2.5, -0.3, 0.3, 4.3, 0.3);
		assertEquals(0, MaceCueController.ticksUntilSmash(box, new Vec3(0.0, 4.12, 0.0), new Vec3(0.0, -0.8, 0.0),
				GRAVITY, 5.0, MOB, Vec3.ZERO, 2.9, moved -> moved.minY < 0.0));
	}

	private static List<String> beats(int firstTicks) {
		MaceCountdown countdown = new MaceCountdown();
		List<String> played = new ArrayList<>();
		for (int ticks = firstTicks; ticks >= 0; ticks--) {
			MaceCountdown.Beat beat = countdown.update(ticks);
			if (beat != MaceCountdown.Beat.NONE) {
				played.add(beat + " " + ticks);
			}
		}
		return played;
	}

	@Test
	void longFallCountsInEvenly() {
		assertEquals(List.of("COUNT 12", "COUNT 6", "STRIKE 0"), beats(30));
	}

	@Test
	void shortFallCountsInFaster() {
		assertEquals(List.of("COUNT 8", "COUNT 4", "STRIKE 0"), beats(8));
	}

	@Test
	void veryShortFallGetsOneCountOrNone() {
		assertEquals(List.of("COUNT 4", "STRIKE 0"), beats(4));
		assertEquals(List.of("STRIKE 0"), beats(2));
	}

	@Test
	void strikeDoesNotRepeatUntilReset() {
		MaceCountdown countdown = new MaceCountdown();
		assertEquals(MaceCountdown.Beat.STRIKE, countdown.update(0));
		assertEquals(MaceCountdown.Beat.NONE, countdown.update(-1));
		assertEquals(MaceCountdown.Beat.NONE, countdown.update(0));
		countdown.reset();
		assertEquals(MaceCountdown.Beat.STRIKE, countdown.update(0));
	}
}
