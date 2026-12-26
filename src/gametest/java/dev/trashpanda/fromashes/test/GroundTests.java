package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.geology.GeologyBlocks;
import dev.trashpanda.fromashes.geology.Rock;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.Set;
import java.util.TreeSet;

/** The game decides by a tag what the ground is, where snow lies and what keeps the rain off. */
public class GroundTests {
	private static final BlockPos PLACE = new BlockPos(3, 1, 3);
	/** Rain has to reach what hangs or dries here, so these are not ground, although they are solid enough to stop you. */
	private static final Set<String> OPEN = Set.of("drying_rack", "hide_frame", "large_hide_frame", "unfired_pottery", "stakes", "leaf_bed", "pole", "young_trunk");

	@GameTest
	public void everySolidBlockIsGround(final GameTestHelper helper) {
		Set<String> wrong = new TreeSet<>();
		for (Block block : BuiltInRegistries.BLOCK) {
			var id = BuiltInRegistries.BLOCK.getKey(block);
			if (id.getNamespace().equals(Ashes.MOD_ID)) {
				boolean solid = block.getStateDefinition().getPossibleStates().stream().anyMatch(BlockState::isSolid);
				boolean ground = block.defaultBlockState().is(BlockTags.BLOCKS_MOTION_NO_LEAVES);
				if ((solid && !OPEN.contains(id.getPath()) && !id.getPath().endsWith("_leaves")) != ground) {
					wrong.add(id.getPath());
				}
			}
		}

		helper.assertTrue(wrong.isEmpty(), "wrong in blocks_motion_no_leaves: " + wrong);
		helper.succeed();
	}

	/** Chunks saved before the rocks were in the tag have the height of whatever lay under them. */
	@GameTest(skyAccess = true)
	public void oldChunksLearnTheirGround(final GameTestHelper helper) {
		helper.setBlock(PLACE, GeologyBlocks.rock(Rock.GRANITE));
		ServerLevel level = helper.getLevel();
		BlockPos rock = helper.absolutePos(PLACE);
		LevelChunk chunk = level.getChunkAt(rock);
		helper.assertTrue(height(level, rock) == rock.getY() + 1, "rock is not ground");
		chunk.setHeightmap(Heightmap.Types.MOTION_BLOCKING, new long[chunk.getHeightmap(Heightmap.Types.MOTION_BLOCKING).getRawData().length]);
		helper.assertTrue(height(level, rock) < rock.getY(), "the height is still right");
		ServerChunkEvents.CHUNK_LOAD.invoker().onChunkLoad(level, chunk, false);
		helper.assertTrue(height(level, rock) == rock.getY() + 1, "the height stays wrong");
		helper.succeed();
	}

	private static int height(final ServerLevel level, final BlockPos pos) {
		return level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ());
	}
}
