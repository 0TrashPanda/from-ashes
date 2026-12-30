package dev.trashpanda.fromashes.charcoal;

import dev.trashpanda.fromashes.core.Ignitable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.Set;

/** Tightly stacked logs. Covered with earth and lit through the last opening, they turn into charcoal. In the open they burn up. */
public final class WoodpileBlock extends BaseEntityBlock implements Ignitable {
	public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
	public static final BooleanProperty LIT = BlockStateProperties.LIT;
	/** Most of the wood is charcoal by now. The smoke turns thin, and who opens it finds charred pieces. */
	public static final BooleanProperty CHARRED = BooleanProperty.create("charred");
	/** The most that burn as one mound. */
	public static final int LARGEST_MOUND = 64;
	private static final int DEEPEST_COVER = 4;
	private static final int THICK_PUFFS = 3;

	public WoodpileBlock(final Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(AXIS, Direction.Axis.X).setValue(LIT, false).setValue(CHARRED, false));
	}

	/** Every pile that touches this one, directly or through others. */
	static Set<BlockPos> mound(final Level level, final BlockPos start) {
		Set<BlockPos> found = new LinkedHashSet<>(Set.of(start));
		Deque<BlockPos> open = new ArrayDeque<>(found);
		while (!open.isEmpty() && found.size() < LARGEST_MOUND) {
			BlockPos pos = open.remove();
			for (Direction side : Direction.values()) {
				BlockPos next = pos.relative(side);
				if (found.size() < LARGEST_MOUND && level.isLoaded(next) && level.getBlockState(next).is(Charcoal.WOODPILE) && found.add(next)) {
					open.add(next);
				}
			}
		}

		return found;
	}

	/** Sides of one pile that air can reach. What burns itself is no cover. */
	static int openSides(final Level level, final BlockPos pos) {
		int open = 0;
		for (Direction side : Direction.values()) {
			BlockPos next = pos.relative(side);
			if (!level.isLoaded(next)) {
				continue;
			}

			BlockState cover = level.getBlockState(next);
			boolean closed = cover.is(Charcoal.WOODPILE) || cover.isFaceSturdy(level, next, side.getOpposite()) && !cover.ignitedByLava();
			open += closed ? 0 : 1;
		}

		return open;
	}

	@Override
	public boolean canIgnite(final BlockState state) {
		return !state.getValue(LIT);
	}

	/** Air may only come in through the hole you light it through. */
	@Override
	public @Nullable Component whyNot(final Level level, final BlockPos pos) {
		int open = 0;
		for (BlockPos pile : mound(level, pos)) {
			open += openSides(level, pile);
		}

		return open > 1 ? Component.translatable("message.from-ashes.woodpile.open", open - 1) : null;
	}

	@Override
	public void ignite(final ServerLevel level, final BlockPos pos, final BlockState state) {
		for (BlockPos pile : mound(level, pos)) {
			if (level.getBlockEntity(pile) instanceof WoodpileBlockEntity wood) {
				wood.startGlowing(level);
			}
		}

		for (var player : level.players()) {
			if (player.blockPosition().closerThan(pos, 8.0)) {
				player.sendOverlayMessage(Component.translatable("message.from-ashes.woodpile.lit"));
			}
		}
	}

	/** Smoke finds its way out through the earth, which is how you know it is still going: thick and white at first, thin and bluish when it is nearly done. */
	@Override
	public void animateTick(final BlockState state, final Level level, final BlockPos pos, final RandomSource random) {
		boolean thin = state.getValue(CHARRED);
		if (!state.getValue(LIT) || thin && random.nextInt(2) != 0) {
			return;
		}

		BlockPos out = pos.above();
		for (int i = 0; i < DEEPEST_COVER; i++) {
			if (!level.getBlockState(out).isSolidRender()) {
				for (int puff = thin ? 1 : THICK_PUFFS; puff > 0; puff--) {
					level.addParticle(thin ? Charcoal.THIN_SMOKE : ParticleTypes.CAMPFIRE_COSY_SMOKE,
						out.getX() + random.nextDouble(), out.getY() + 0.1, out.getZ() + random.nextDouble(), 0.0, 0.03, 0.0);
				}

				return;
			}

			out = out.above();
		}
	}

	@Override
	public BlockState getStateForPlacement(final BlockPlaceContext context) {
		return this.defaultBlockState().setValue(AXIS, context.getHorizontalDirection().getAxis());
	}

	@Override
	public BlockEntity newBlockEntity(final BlockPos pos, final BlockState state) {
		return new WoodpileBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(final Level level, final BlockState state, final BlockEntityType<T> type) {
		return level.isClientSide() || !state.getValue(LIT) ? null : createTickerHelper(type, Charcoal.WOODPILE_ENTITY, WoodpileBlockEntity::tick);
	}

	@Override
	protected BlockState rotate(final BlockState state, final Rotation rotation) {
		return RotatedPillarBlock.rotatePillar(state, rotation);
	}

	@Override
	protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(AXIS, LIT, CHARRED);
	}
}
