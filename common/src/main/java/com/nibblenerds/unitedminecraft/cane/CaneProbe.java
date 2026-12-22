package com.nibblenerds.unitedminecraft.cane;

import java.util.function.IntFunction;

/**
 * What the tip of the white cane meets in one column of blocks: a wall, ground, liquid or a
 * drop. Kept free of Minecraft's block classes so it can be unit tested - {@link WhiteCane}
 * turns each block into a {@link Cell}.
 */
final class CaneProbe {
	/** The tallest rise a player walks up without jumping; anything higher is in the way. */
	private static final double STEP_HEIGHT = 0.6;
	private static final double BODY_HEIGHT = 1.8;
	/** The furthest down that still counts as a step rather than a drop. */
	private static final double STEP_DOWN = 1.01;

	private CaneProbe() {
	}

	enum Liquid {
		NONE, WATER, LAVA
	}

	enum Kind {
		GROUND, WALL, WATER, LAVA, DROP
	}

	/**
	 * One block of a column.
	 *
	 * @param minY bottom of its collision shape within the block
	 * @param maxY top of its collision shape within the block, at most minY if it has none
	 */
	record Cell(double minY, double maxY, Liquid liquid) {
		static final Cell AIR = new Cell(0, 0, Liquid.NONE);

		boolean solid() {
			return maxY > minY;
		}
	}

	/** What was found, and the height of the block that made it (the feet's block for a drop). */
	record Reading(Kind kind, int y) {
	}

	/** Reads one column from head height down to just below a step, for a walker at {@code feetY}. */
	static Reading read(double feetY, IntFunction<Cell> column) {
		int top = (int) Math.floor(feetY + BODY_HEIGHT);
		int bottom = (int) Math.floor(feetY) - 2;
		for (int y = top; y >= bottom; y--) {
			Cell cell = column.apply(y);
			if (cell.solid()) {
				double low = y + cell.minY();
				double high = y + cell.maxY();
				if (low >= feetY + BODY_HEIGHT) {
					continue; // overhead, out of the cane's way
				}
				if (high > feetY + STEP_HEIGHT) {
					return new Reading(Kind.WALL, y);
				}
				if (high >= feetY - STEP_DOWN) {
					return new Reading(Kind.GROUND, y);
				}
				break;
			}
			if (cell.liquid() != Liquid.NONE && y <= feetY + STEP_HEIGHT) {
				if (y + 1 < feetY - STEP_DOWN) {
					break;
				}
				return new Reading(cell.liquid() == Liquid.LAVA ? Kind.LAVA : Kind.WATER, y);
			}
		}
		return new Reading(Kind.DROP, (int) Math.floor(feetY));
	}
}
