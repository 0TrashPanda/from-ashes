package dev.trashpanda.fromashes.climate;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Where snow comes first and stays longest, so that it goes in patches and layers and not square by square. The game picks a random place, and
 * from there this looks for the next place in the order: a few steps along the ground, always to where the snow should go or come sooner.
 */
public final class Drifts {
	/** First far, then near, so that a few looks are enough to find the edge of a patch. */
	private static final int[] STEPS = {5, 5, 3, 2, 1, 1, 1};
	/** How many layers deeper the best place for snow is than an average one, when there is enough snow. */
	private static final float LAYERS = 4.0F;

	private Drifts() {
	}

	/** Smooth noise from -1 to 1, the same near and far. */
	static float patch(final int x, final int z) {
		return 1.6F * ClimateMath.patch(x, z, 14.0F) + 0.4F * ClimateMath.patch(x + 1000, z - 1000, 5.0F) - 1.0F;
	}

	/** How well snow keeps on this ground, around 0: badly on slopes to the sun, under trees, by water and by fires, and well in hollows and shade. */
	public static float keeps(final ServerLevel level, final BlockPos pos) {
		int north = above(level, pos, 0, -4);
		int south = above(level, pos, 0, 4);
		int around = north + south + above(level, pos, -4, 0) + above(level, pos, 4, 0);
		// The sun stands in the south: what is low there is lit, what is high there gives shade.
		float keeps = patch(pos.getX(), pos.getZ()) + 0.06F * (south - north) + 0.03F * around;
		if (height(level, Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ()) > pos.getY() + 1) {
			keeps -= 0.5F;
		}

		// Wind and sun clear the crowns first.
		if (level.getBlockState(pos.below()).is(BlockTags.LEAVES)) {
			keeps -= 0.7F;
		}

		for (Direction side : Direction.Plane.HORIZONTAL) {
			BlockPos bank = pos.relative(side, 2);
			if (level.hasChunkAt(bank) && level.getFluidState(bank.below()).isSource()) {
				keeps -= 0.4F;
				break;
			}
		}

		return keeps - 0.1F * level.getBrightness(LightLayer.BLOCK, pos);
	}

	private static int above(final ServerLevel level, final BlockPos pos, final int x, final int z) {
		return Math.clamp(height(level, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX() + x, pos.getZ() + z) - pos.getY(), -5, 5);
	}

	private static int height(final ServerLevel level, final Heightmap.Types type, final int x, final int z) {
		return level.getHeight(type, x, z);
	}

	/** Where snow lies in a column, or comes to lie: on a crown, or on the ground if the crown is bare. */
	static BlockPos surface(final ServerLevel level, final BlockPos column) {
		BlockPos top = SnowCover.foot(level, level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, column));
		return SnowAndIce.staysOn(level, top.below()) ? top : SnowCover.foot(level, level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column));
	}

	/** The place nearby that loses its snow before this one. */
	static BlockPos melting(final ServerLevel level, final BlockPos from) {
		return walk(level, from, false, 0);
	}

	/** The place nearby where snow comes to lie before this one. */
	static BlockPos falling(final ServerLevel level, final BlockPos from, final int most) {
		return walk(level, from, true, most);
	}

	private static BlockPos walk(final ServerLevel level, final BlockPos from, final boolean falling, final int most) {
		BlockPos here = from;
		float best = order(level, here, falling);
		for (int step : STEPS) {
			BlockPos next = null;
			for (Direction side : Direction.Plane.HORIZONTAL) {
				BlockPos column = here.relative(side, step);
				if (!level.hasChunkAt(column)) {
					continue;
				}

				BlockPos surface = surface(level, column);
				if (Math.abs(surface.getY() - here.getY()) > step || !(falling ? hasRoom(level, surface, most) : SnowCover.layers(level, surface) > 0)) {
					continue;
				}

				float order = order(level, surface, falling);
				if (order > best) {
					best = order;
					next = surface;
				}
			}

			if (next != null) {
				here = next;
			}
		}

		return here;
	}

	/** The highest goes first: when snow falls that is where little lies yet and it keeps, when it melts the other way around. */
	private static float order(final ServerLevel level, final BlockPos pos, final boolean falling) {
		float order = LAYERS * keeps(level, pos) - SnowCover.layers(level, pos);
		return falling ? order : -order;
	}

	/** Whether one more layer can lie on this surface. */
	static boolean hasRoom(final ServerLevel level, final BlockPos surface, final int most) {
		BlockState state = level.getBlockState(surface);
		return (state.isAir() || state.is(Blocks.SNOW) || SnowCover.holds(state)) && SnowCover.layers(level, surface, state) < most && SnowCover.canLie(level, surface);
	}
}
