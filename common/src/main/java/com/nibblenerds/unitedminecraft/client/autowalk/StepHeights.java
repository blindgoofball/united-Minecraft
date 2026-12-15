package com.nibblenerds.unitedminecraft.client.autowalk;

/**
 * Whether the next waypoint is a step the player has to jump to reach. {@link AutoWalkController}
 * used to compare the waypoint's block row with the one the player's feet are in, which counts a
 * slab, soul sand, a path block or a carpet as a full block up - their top is lower than the next
 * row - and held jump the whole way across them.
 */
final class StepHeights {
	private StepHeights() {
	}

	/**
	 * @param playerY the height of the player's feet
	 * @param floorY the height of the floor at the waypoint (see {@code WalkNodeEvaluator#getFloorLevel})
	 * @param maxUpStep how high the player walks up without jumping
	 */
	static boolean needsJump(double playerY, double floorY, double maxUpStep) {
		return floorY - playerY > maxUpStep;
	}
}
