package com.nibblenerds.unitedminecraft.client.combat;

/** When to play each beat of {@link MaceCueController}'s count-in, from the ticks left until the hit. */
final class MaceCountdown {
	enum Beat {
		NONE, COUNT, STRIKE
	}

	/** The spacing of the beats, in ticks, when the fall is long enough for it. */
	private static final int FULL_INTERVAL = 6;
	/** Beats closer together than this can't be told apart as a rhythm. */
	private static final int MIN_INTERVAL = 3;

	private int countsPlayed;
	private int interval;
	private boolean done;

	void reset() {
		countsPlayed = 0;
		interval = 0;
		done = false;
	}

	/** Whether the strike beat has played; nothing more does until {@link #reset}. */
	boolean isDone() {
		return done;
	}

	/** @param ticks ticks until the hit is possible, or -1 if it isn't going to be */
	Beat update(int ticks) {
		if (done) {
			return Beat.NONE;
		}
		if (ticks < 0) {
			reset();
			return Beat.NONE;
		}
		if (ticks == 0) {
			done = true;
			return Beat.STRIKE;
		}
		if (countsPlayed == 0 && ticks <= 2 * FULL_INTERVAL) {
			if (ticks >= 2 * MIN_INTERVAL) {
				// A short fall gets both counts, closer together.
				interval = Math.min(FULL_INTERVAL, ticks / 2);
				countsPlayed = 1;
				return Beat.COUNT;
			}
			// Too late for two: one count if there's room for it, and no second.
			countsPlayed = 2;
			return ticks >= MIN_INTERVAL ? Beat.COUNT : Beat.NONE;
		}
		if (countsPlayed == 1 && ticks <= interval) {
			countsPlayed = 2;
			return Beat.COUNT;
		}
		return Beat.NONE;
	}
}
