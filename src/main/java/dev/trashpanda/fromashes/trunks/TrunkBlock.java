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
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/** Wood that grew straight up. */
public final class TrunkBlock extends LivingWood {
	public static final EnumProperty<Quarter> QUARTER = EnumProperty.create("quarter", Quarter.class);
	public static final IntegerProperty WIDTH = IntegerProperty.create("width", 1, 7);

	private static final int[] PIXELS = {3, 4, 6, 8, 10, 12, 14};
	/** Of a great trunk, from its middle to the bark. */
	private static final int[] GREAT_PIXELS = {4, 6, 8, 10, 12, 14, 16};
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
			int x = 16 * quarter.cornerX();
			int z = 16 * quarter.cornerZ();
			for (int width = 0; width < PIXELS.length; width++) {
				int reach = GREAT_PIXELS[width];
				shapes[quarter.ordinal()][width] = quarter == Quarter.WHOLE ? Block.column(PIXELS[width], 0.0, 16.0)
					: Block.box(Math.max(0, x - reach), 0.0, Math.max(0, z - reach), Math.min(16, x + reach), 16.0, Math.min(16, z + reach));
			}
		}

		return shapes;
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
