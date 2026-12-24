package dev.trashpanda.fromashes.tools;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ToolStatsTest {
	private static final float WOOD = 0.6F;
	private static final float CORD = 0.35F;

	@Test
	void obsidianCutsBestAndBreaksFirst() {
		ToolStats obsidian = ToolStats.of(ToolKind.KNIFE, 1.0F, 0.08F, WOOD, CORD);
		ToolStats flint = ToolStats.of(ToolKind.KNIFE, 0.85F, 0.35F, WOOD, CORD);
		ToolStats basalt = ToolStats.of(ToolKind.KNIFE, 0.45F, 0.85F, WOOD, CORD);
		assertTrue(obsidian.speed() > flint.speed() && flint.speed() > basalt.speed());
		assertTrue(obsidian.uses() * 2 < flint.uses() && flint.uses() * 2 <= basalt.uses() + 1);
	}

	@Test
	void theWeakestJointDecides() {
		ToolStats cord = ToolStats.of(ToolKind.AXE, 0.5F, 0.8F, WOOD, CORD);
		ToolStats betterHandle = ToolStats.of(ToolKind.AXE, 0.5F, 0.8F, 1.0F, CORD);
		ToolStats betterBinding = ToolStats.of(ToolKind.AXE, 0.5F, 0.8F, WOOD, WOOD);
		assertEquals(cord.uses(), betterHandle.uses());
		assertTrue(betterBinding.uses() > cord.uses());
	}
}
