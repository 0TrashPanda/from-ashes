package dev.trashpanda.fromashes.growing;

import dev.trashpanda.fromashes.core.AshesConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.gamerules.GameRules;

import java.util.ArrayList;
import java.util.List;

/** A field does not wait for its farmer: whatever grows makes up for the days nobody was there. */
final class CatchUp {
	/** A crop is ripe long before this. */
	private static final int MOST = 400;

	private CatchUp() {
	}

	static void grow(final ServerLevel level, final LevelChunk chunk, final long since) {
		if (!AshesConfig.get().seasonalGrowth) {
			return;
		}

		long now = level.getOverworldClockTime();
		int ticks = GrowthMath.missedTicks(now - since, level.getGameRules().get(GameRules.RANDOM_TICK_SPEED), MOST);
		List<BlockPos> plants = find(chunk);
		try {
			for (int tick = 0; tick < ticks; tick++) {
				Growing.pretend(since + (now - since) * tick / ticks);
				for (BlockPos pos : plants) {
					// It may have become a tree or have withered by now.
					BlockState state = level.getBlockState(pos);
					if (state.is(Growing.SEASONAL) && state.isRandomlyTicking()) {
						state.randomTick(level, pos, level.getRandom());
					}
				}
			}
		} finally {
			Growing.pretend(null);
		}
	}

	private static List<BlockPos> find(final LevelChunk chunk) {
		List<BlockPos> plants = new ArrayList<>();
		for (int index = 0; index < chunk.getSectionsCount(); index++) {
			LevelChunkSection section = chunk.getSection(index);
			if (!section.maybeHas(state -> state.is(Growing.SEASONAL))) {
				continue;
			}

			int bottom = SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(index));
			for (int cell = 0; cell < 4096; cell++) {
				int x = cell & 15;
				int z = cell >> 4 & 15;
				int y = cell >> 8;
				if (section.getBlockState(x, y, z).is(Growing.SEASONAL)) {
					plants.add(chunk.getPos().getBlockAt(x, bottom + y, z));
				}
			}
		}

		return plants;
	}
}
