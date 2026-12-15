package com.nibblenerds.unitedminecraft.client.autowalk;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** {@link StepHeights} - Auto-Walk jumping only for a step the player cannot simply walk up. */
class StepHeightsTest {
	private static final double STEP = 0.6;

	@Test
	void aFullBlockUpNeedsAJump() {
		assertTrue(StepHeights.needsJump(64.0, 65.0, STEP));
	}

	@Test
	void aSlabUpFromTheGroundIsWalkedUp() {
		assertFalse(StepHeights.needsJump(64.0, 64.5, STEP));
	}

	@Test
	void walkingAcrossSlabsOrSoulSandNeedsNoJump() {
		assertFalse(StepHeights.needsJump(64.5, 64.5, STEP));
		assertFalse(StepHeights.needsJump(64.875, 64.875, STEP));
	}

	@Test
	void soulSandUpFromTheGroundIsStillAJump() {
		assertTrue(StepHeights.needsJump(64.0, 64.875, STEP));
	}

	@Test
	void aFullBlockUpFromASlabIsWalkedUp() {
		assertFalse(StepHeights.needsJump(64.5, 65.0, STEP));
	}

	@Test
	void aDropNeedsNoJump() {
		assertFalse(StepHeights.needsJump(66.0, 64.0, STEP));
	}
}
