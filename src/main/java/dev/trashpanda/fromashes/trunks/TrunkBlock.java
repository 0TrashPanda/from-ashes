package dev.trashpanda.fromashes.trunks;

import dev.trashpanda.fromashes.youngtrees.YoungTree;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/** Wood that grew straight up. */
public final class TrunkBlock extends LivingWood {
	public static final EnumProperty<Quarter> QUARTER = EnumProperty.create("quarter", Quarter.class);
	public static final IntegerProperty WIDTH = IntegerProperty.create("width", 1, 7);

	private static final int[] PIXELS = {3, 4, 6, 8, 10, 12, 14};
	/** Of a great trunk, from its middle to the bark. */
	private static final int[] GREAT_PIXELS = {4, 6, 8, 10, 12, 14, 16};
	/** Thinner than this nobody sees the corners. */
	private static final double ROUND_FROM = 4.0;
	/** So that as much of it is cut away as is left out. */
	private static final double EVEN_SIDE = 0.65;
	private static final VoxelShape[][] SHAPES = shapes();

	TrunkBlock(final Properties properties) {
		super(properties);
		this.registerDefaultState(this.defaultBlockState().setValue(KIND, YoungTree.OAK).setValue(QUARTER, Quarter.WHOLE).setValue(WIDTH, 4));
	}

	/** Through all of it, or of a great trunk from its middle to its bark. */
	@Override
	public int pixels(final BlockState state) {
		return (state.getValue(QUARTER) == Quarter.WHOLE ? PIXELS : GREAT_PIXELS)[state.getValue(WIDTH) - 1];
	}

	static int width(final float pixels, final Quarter quarter) {
		return closest(quarter == Quarter.WHOLE ? PIXELS : GREAT_PIXELS, pixels);
	}

	private static VoxelShape[][] shapes() {
		VoxelShape[][] shapes = new VoxelShape[Quarter.values().length][PIXELS.length];
		for (Quarter quarter : Quarter.values()) {
			for (int width = 0; width < PIXELS.length; width++) {
				shapes[quarter.ordinal()][width] = quarter == Quarter.WHOLE ? round(8.0, 8.0, PIXELS[width] / 2.0) : round(16.0 * quarter.cornerX(), 16.0 * quarter.cornerZ(), GREAT_PIXELS[width]);
			}
		}

		return shapes;
	}

	/** Without its corners, as it is drawn. */
	private static VoxelShape round(final double x, final double z, final double radius) {
		if (radius < ROUND_FROM) {
			return post(x, z, radius, radius);
		}

		double side = Math.rint(radius * EVEN_SIDE);
		return Shapes.or(post(x, z, radius, side), post(x, z, side, radius)).optimize();
	}

	private static VoxelShape post(final double x, final double z, final double wide, final double deep) {
		return Block.box(Math.max(0.0, x - wide), 0.0, Math.max(0.0, z - deep), Math.min(16.0, x + wide), 16.0, Math.min(16.0, z + deep));
	}

	@Override
	protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
		return SHAPES[state.getValue(QUARTER).ordinal()][state.getValue(WIDTH) - 1];
	}

	@Override
	protected List<ItemStack> getDrops(final BlockState state, final LootParams.Builder params) {
		return List.of(new ItemStack(state.getValue(KIND).log()));
	}

	@Override
	protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(KIND, QUARTER, WIDTH);
	}
}
