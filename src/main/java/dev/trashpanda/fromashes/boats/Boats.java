package dev.trashpanda.fromashes.boats;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesModule;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/** A boat is two logs, hollowed out with an axe and with fire. */
public final class Boats implements AshesModule {
	static final TagKey<Item> AXES = Ashes.itemTag("splits_wood");

	public static final UnfinishedBoatBlock UNFINISHED = Ashes.block("unfinished_boat", UnfinishedBoatBlock::new,
		BlockBehaviour.Properties.of().noOcclusion().strength(2.0F).sound(BlockSoundSets.WOOD).pushReaction(PushReaction.IMMOVEABLE)
			.lightLevel(state -> state.getValue(UnfinishedBoatBlock.LIT) ? 12 : 0));
	public static final BlockEntityType<UnfinishedBoatBlockEntity> UNFINISHED_ENTITY = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE, Ashes.id("unfinished_boat"), FabricBlockEntityTypeBuilder.create(UnfinishedBoatBlockEntity::new, UNFINISHED).build()
	);

	@Override
	public void initialize() {
		UseBlockCallback.EVENT.register(Boats::begin);
	}

	/** The first stroke of an axe, on top of one of two logs that lie end to end. */
	private static InteractionResult begin(final Player player, final Level level, final InteractionHand hand, final BlockHitResult hit) {
		BlockPos pos = hit.getBlockPos();
		if (hand != InteractionHand.MAIN_HAND || hit.getDirection() != Direction.UP || !player.getMainHandItem().is(AXES) || !player.mayBuild() || player.isSecondaryUseActive()) {
			return InteractionResult.PASS;
		}

		BoatWood wood = lying(level, pos);
		if (wood == null) {
			return InteractionResult.PASS;
		}

		Direction other = other(level, pos, wood, hit);
		if (other == null) {
			return InteractionResult.PASS;
		}

		if (level instanceof ServerLevel server) {
			BlockState half = UNFINISHED.defaultBlockState().setValue(UnfinishedBoatBlock.WOOD, wood);
			// The first half has nothing to hold on to until the second is there.
			server.setBlock(pos, half.setValue(UnfinishedBoatBlock.FACING, other), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
			server.setBlock(pos.relative(other), half.setValue(UnfinishedBoatBlock.FACING, other.getOpposite()), Block.UPDATE_ALL);
			UnfinishedBoatBlockEntity boat = UnfinishedBoatBlock.boat(server, pos);
			if (boat != null) {
				boat.work(server, player);
			}
		}

		return InteractionResult.SUCCESS;
	}

	/** The wood of a log that lies on the ground with nothing on it. A log that lies on others is a wall. */
	private static @Nullable BoatWood lying(final Level level, final BlockPos pos) {
		BlockState log = level.getBlockState(pos);
		BlockState ground = level.getBlockState(pos.below());
		return log.getValueOrElse(BlockStateProperties.AXIS, Direction.Axis.Y).isHorizontal() && level.getBlockState(pos.above()).isAir()
			&& !ground.is(BlockTags.LOGS) && ground.isFaceSturdy(level, pos.below(), Direction.UP) ? BoatWood.of(log) : null;
	}

	/** Which way the second log is. In a longer row it is the one nearest to where the axe struck. */
	private static @Nullable Direction other(final Level level, final BlockPos pos, final BoatWood wood, final BlockHitResult hit) {
		Direction.Axis axis = level.getBlockState(pos).getValue(BlockStateProperties.AXIS);
		Direction near = Direction.fromAxisAndDirection(axis,
			hit.getLocation().get(axis) - pos.get(axis) >= 0.5 ? Direction.AxisDirection.POSITIVE : Direction.AxisDirection.NEGATIVE);
		for (Direction side : new Direction[]{near, near.getOpposite()}) {
			BlockPos next = pos.relative(side);
			if (lying(level, next) == wood && level.getBlockState(next).getValue(BlockStateProperties.AXIS) == axis) {
				return side;
			}
		}

		return null;
	}
}
