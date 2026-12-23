package com.nibblenerds.unitedminecraft.client.menu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

import net.minecraft.network.chat.Component;

class AnvilCostNarrationTest {
	private static final Component COST = Component.translatable("container.repair.cost", 5);
	private static final Component TOO_EXPENSIVE = Component.translatable("container.repair.expensive");

	@Test
	void saysNothingWithoutACost() {
		assertNull(AnvilCostNarration.describe(0, true, false, true));
	}

	@Test
	void saysTheCostOfAResult() {
		assertEquals(COST, AnvilCostNarration.describe(5, true, false, true));
	}

	@Test
	void saysNothingWhenThereIsNoResult() {
		assertNull(AnvilCostNarration.describe(5, false, false, false));
	}

	@Test
	void addsThatTheLevelsAreShort() {
		assertEquals(Component.empty().append(COST).append(Component.literal(", "))
						.append(Component.translatable("united_minecraft.menu.anvil_not_enough_levels")),
				AnvilCostNarration.describe(5, true, false, false));
	}

	@Test
	void saysTooExpensiveThoughTheResultSlotIsEmpty() {
		assertEquals(TOO_EXPENSIVE, AnvilCostNarration.describe(40, false, false, false));
	}

	@Test
	void creativeHasNoCostLimit() {
		assertEquals(Component.translatable("container.repair.cost", 40),
				AnvilCostNarration.describe(40, true, true, true));
	}
}
