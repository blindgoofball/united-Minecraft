package com.nibblenerds.unitedminecraft.cane;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;

import org.junit.jupiter.api.Test;

class WhiteCaneTest {
	private static final CaneProbe.Cell FULL = new CaneProbe.Cell(0, 1, CaneProbe.Liquid.NONE);

	private static CaneProbe.Kind read(double feetY, Map<Integer, CaneProbe.Cell> column) {
		return CaneProbe.read(feetY, y -> column.getOrDefault(y, CaneProbe.Cell.AIR)).kind();
	}

	@Test
	void namesAreMatchedLoosely() {
		assertTrue(WhiteCane.isCaneName("White Cane"));
		assertTrue(WhiteCane.isCaneName(" white cane "));
		assertFalse(WhiteCane.isCaneName("white candy cane"));
	}

	@Test
	void levelGroundAndOneBlockDownAreGround() {
		assertEquals(CaneProbe.Kind.GROUND, read(64, Map.of(63, FULL)));
		assertEquals(CaneProbe.Kind.GROUND, read(64, Map.of(62, FULL)));
	}

	@Test
	void twoBlocksDownIsADrop() {
		assertEquals(CaneProbe.Kind.DROP, read(64, Map.of(61, FULL)));
		assertEquals(CaneProbe.Kind.DROP, read(64, Map.of()));
	}

	@Test
	void anythingTooTallToStepOntoIsAWall() {
		assertEquals(CaneProbe.Kind.WALL, read(64, Map.of(63, FULL, 64, FULL)));
		assertEquals(CaneProbe.Kind.WALL, read(64, Map.of(63, FULL, 65, FULL)));
		// A fence's collision is one and a half blocks tall.
		assertEquals(CaneProbe.Kind.WALL, read(64, Map.of(64, new CaneProbe.Cell(0, 1.5, CaneProbe.Liquid.NONE))));
	}

	@Test
	void aSlabStepAndACeilingAreNotInTheWay() {
		CaneProbe.Cell slab = new CaneProbe.Cell(0, 0.5, CaneProbe.Liquid.NONE);
		assertEquals(CaneProbe.Kind.GROUND, read(64, Map.of(64, slab)));
		assertEquals(CaneProbe.Kind.GROUND, read(64, Map.of(63, FULL, 66, FULL)));
	}

	@Test
	void liquidIsReportedUnlessItIsFarBelow() {
		CaneProbe.Cell water = new CaneProbe.Cell(0, 0, CaneProbe.Liquid.WATER);
		CaneProbe.Cell lava = new CaneProbe.Cell(0, 0, CaneProbe.Liquid.LAVA);
		assertEquals(CaneProbe.Kind.WATER, read(64, Map.of(63, water)));
		assertEquals(CaneProbe.Kind.LAVA, read(64, Map.of(63, lava)));
		assertEquals(CaneProbe.Kind.DROP, read(64.5, Map.of(62, water)));
	}
}
