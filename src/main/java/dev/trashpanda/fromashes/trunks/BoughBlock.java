package dev.trashpanda.fromashes.trunks;

import dev.trashpanda.fromashes.youngtrees.YoungTree;
import dev.trashpanda.fromashes.youngtrees.YoungTrees;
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

/** Wood that grew to a side. It knows what it comes from, so that it can be drawn as one bough, however it bends. */
public final class BoughBlock extends LivingWood {
	public static final EnumProperty<From> FROM = EnumProperty.create("from", From.class);
	public static final IntegerProperty WIDTH = IntegerProperty.create("width", 1, 4);

	private static final int[] PIXELS = {3, 4, 6, 9};
	private static final VoxelShape[][] SHAPES = shapes();

	BoughBlock(final Properties properties) {
		super(properties);
		this.registerDefaultState(this.defaultBlockState().setValue(KIND, YoungTree.OAK).setValue(FROM, From.DOWN).setValue(WIDTH, 2));
	}

	@Override
	public int pixels(final BlockState state) {
		return PIXELS[state.getValue(WIDTH) - 1];
	}

	static int width(final float pixels) {
		return closest(PIXELS, pixels);
	}

	private static VoxelShape[][] shapes() {
		VoxelShape[][] shapes = new VoxelShape[From.values().length][PIXELS.length];
		for (From from : From.values()) {
			for (int width = 0; width < PIXELS.length; width++) {
				shapes[from.ordinal()][width] = shape(from, PIXELS[width] / 2.0);
			}
		}

		return shapes;
	}

	/** From its middle to the side, edge or corner that it comes over. */
	private static VoxelShape shape(final From from, final double half) {
		VoxelShape shape = Shapes.empty();
		for (int step = 0; step <= 2; step++) {
			double out = step * (8.0 - half) / 2.0;
			double x = 8.0 + from.x() * out;
			double y = 8.0 + from.y() * out;
			double z = 8.0 + from.z() * out;
			shape = Shapes.or(shape, Block.box(x - half, y - half, z - half, x + half, y + half, z + half));
		}

		return shape.optimize();
	}

	@Override
	protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
		return SHAPES[state.getValue(FROM).ordinal()][state.getValue(WIDTH) - 1];
	}

	/** What is too thin for a log is a pole. */
	@Override
	protected List<ItemStack> getDrops(final BlockState state, final LootParams.Builder params) {
		return List.of(new ItemStack(isThin(state) ? YoungTrees.POLE : state.getValue(KIND).log()));
	}

	@Override
	protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(KIND, FROM, WIDTH);
	}
}
