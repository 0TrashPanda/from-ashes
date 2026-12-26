package dev.trashpanda.fromashes.trunks;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesModule;
import net.fabricmc.fabric.api.registry.FlammableBlockRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/** Trees as thick as their size: slim trunks, thinner to the top, with boughs that come out of them. */
public final class Trunks implements AshesModule {
	public static final TrunkBlock TRUNK = Ashes.block("trunk", TrunkBlock::new, wood());
	/** Without its bark. */
	public static final TrunkBlock STRIPPED = Ashes.block("stripped_trunk", TrunkBlock::new, wood());
	public static final BoughBlock BOUGH = Ashes.block("bough", BoughBlock::new, wood());

	/** Fallen, with its bark. */
	public static final LyingTrunkBlock LYING = Ashes.block("lying_trunk", LyingTrunkBlock::new, wood());

	/** On a map it has the colour of its bark. */
	private static BlockBehaviour.Properties wood() {
		return BlockBehaviour.Properties.of().strength(2.0F).noOcclusion().ignitedByLava().mapColor(state -> state.getValue(LivingWood.KIND).log().defaultBlockState()
			.trySetValue(RotatedPillarBlock.AXIS, Direction.Axis.X).getMapColor(EmptyBlockGetter.INSTANCE, BlockPos.ZERO));
	}

	/** Part of a tree that stands. */
	public static boolean is(final BlockState state) {
		return state.getBlock() instanceof LivingWood && !state.is(LYING);
	}

	@Override
	public void initialize() {
		FlammableBlockRegistry.getDefaultInstance().add(TRUNK, 5, 5);
		FlammableBlockRegistry.getDefaultInstance().add(STRIPPED, 5, 5);
		FlammableBlockRegistry.getDefaultInstance().add(LYING, 5, 5);
		FlammableBlockRegistry.getDefaultInstance().add(BOUGH, 5, 15);
	}
}
