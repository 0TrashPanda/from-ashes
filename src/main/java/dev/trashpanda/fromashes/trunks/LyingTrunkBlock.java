package dev.trashpanda.fromashes.trunks;

import dev.trashpanda.fromashes.youngtrees.YoungTree;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/** The trunk of a tree that a storm threw down. */
public final class LyingTrunkBlock extends LivingWood {
	public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
	public static final IntegerProperty WIDTH = IntegerProperty.create("width", 1, 4);

	private static final int[] PIXELS = {6, 8, 10, 12};

	LyingTrunkBlock(final Properties properties) {
		super(properties);
		this.registerDefaultState(this.defaultBlockState().setValue(KIND, YoungTree.OAK).setValue(AXIS, Direction.Axis.X).setValue(WIDTH, 3));
	}

	@Override
	public int pixels(final BlockState state) {
		return PIXELS[state.getValue(WIDTH) - 1];
	}

	@Override
	protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
		int wide = this.pixels(state);
		double side = (16 - wide) / 2.0;
		return state.getValue(AXIS) == Direction.Axis.X ? Block.box(0.0, 0.0, side, 16.0, wide, 16.0 - side) : Block.box(side, 0.0, 0.0, 16.0 - side, wide, 16.0);
	}

	@Override
	protected BlockState rotate(final BlockState state, final Rotation rotation) {
		return rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90 ? state.cycle(AXIS) : state;
	}

	@Override
	protected List<ItemStack> getDrops(final BlockState state, final LootParams.Builder params) {
		return List.of(new ItemStack(state.getValue(KIND).log()));
	}

	@Override
	protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(KIND, AXIS, WIDTH);
	}
}
