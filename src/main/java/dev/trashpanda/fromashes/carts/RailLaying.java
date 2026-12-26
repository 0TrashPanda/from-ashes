package dev.trashpanda.fromashes.carts;

import dev.trashpanda.fromashes.core.BlockNoises;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;

/** Rails are too expensive to leave lying around, so laying and lifting them is quick. Works for every kind of rail. */
final class RailLaying {
	private static final int LONGEST_REACH = 16;
	private static final int LIFTS = 32;

	private RailLaying() {
	}

	/** Using a rail on a rail adds one at the far end, in the direction you look. */
	static InteractionResult extend(final Player player, final Level level, final InteractionHand hand, final BlockHitResult hit) {
		ItemStack held = player.getItemInHand(hand);
		BlockState clicked = level.getBlockState(hit.getBlockPos());
		if (player.isSpectator() || player.isSecondaryUseActive() || !player.mayBuild() || !BaseRailBlock.isRail(clicked)
			|| !(held.getItem() instanceof BlockItem item) || !(item.getBlock() instanceof BaseRailBlock rail)) {
			return InteractionResult.PASS;
		}

		if (!(level instanceof ServerLevel server)) {
			return InteractionResult.SUCCESS;
		}

		Track.End end = Track.follow(level, hit.getBlockPos(), onward(clicked, player), LONGEST_REACH + 1, new ArrayList<>());
		BlockPos pos = placeAfter(level, end, rail);
		if (pos == null || !level.mayInteract(player, pos)) {
			player.sendOverlayMessage(Component.translatable("message.from-ashes.rail.blocked"));
			return InteractionResult.FAIL;
		}

		if (pos.distManhattan(hit.getBlockPos()) > LONGEST_REACH) {
			player.sendOverlayMessage(Component.translatable("message.from-ashes.rail.too_far"));
			return InteractionResult.FAIL;
		}

		BlockState state = rail.defaultBlockState()
			.setValue(rail.getShapeProperty(), end.onward().getAxis() == Direction.Axis.X ? RailShape.EAST_WEST : RailShape.NORTH_SOUTH);
		server.setBlockAndUpdate(pos, state);
		BlockNoises.place(server, pos, rail, 1.0F, 0.8F);
		server.gameEvent(player, GameEvent.BLOCK_PLACE, pos);
		held.consume(1, player);
		return InteractionResult.SUCCESS;
	}

	/**
	 * Nails copper onto a wooden rail that already lies there. The track keeps its shape, and carts can stay on it. A sheet is enough for
	 * two, so it also covers the next one. What is left of it at a single rail is lost: half a sheet is nothing you could keep.
	 */
	static InteractionResult top(final Player player, final Level level, final InteractionHand hand, final BlockHitResult hit) {
		ItemStack held = player.getItemInHand(hand);
		BlockPos pos = hit.getBlockPos();
		BlockState rail = level.getBlockState(pos);
		if (player.isSpectator() || !player.mayBuild() || !held.is(Carts.TOPS_RAILS) || !rail.is(Carts.WOODEN_RAIL) || !level.mayInteract(player, pos)) {
			return InteractionResult.PASS;
		}

		if (level instanceof ServerLevel server) {
			Direction onward = onward(rail, player);
			BlockPos second = woodAt(server, player, Track.next(level, pos, onward));
			if (second == null) {
				Direction back = Track.exits(rail).stream().filter(way -> way != onward).findFirst().orElse(onward);
				second = woodAt(server, player, Track.next(level, pos, back));
			}

			nail(server, player, pos);
			if (second != null) {
				nail(server, player, second);
			} else {
				player.sendOverlayMessage(Component.translatable("message.from-ashes.rail.whole_sheet"));
			}

			BlockNoises.place(server, pos, Carts.COPPER_TOPPED_RAIL, 1.0F, 1.2F);
			held.consume(1, player);
		}

		return InteractionResult.SUCCESS;
	}

	private static @Nullable BlockPos woodAt(final ServerLevel level, final Player player, final @Nullable BlockPos pos) {
		return pos != null && level.getBlockState(pos).is(Carts.WOODEN_RAIL) && level.mayInteract(player, pos) ? pos : null;
	}

	private static void nail(final ServerLevel level, final Player player, final BlockPos pos) {
		level.setBlock(pos, Carts.COPPER_TOPPED_RAIL.withPropertiesOf(level.getBlockState(pos)), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SKIP_ON_PLACE);
		level.gameEvent(player, GameEvent.BLOCK_CHANGE, pos);
	}

	/** The way along a rail that you look. */
	private static Direction onward(final BlockState rail, final Player player) {
		Direction look = player.getDirection();
		var exits = Track.exits(rail);
		return exits.contains(look) ? look : along(exits.getFirst(), player) >= along(exits.getLast(), player) ? exits.getFirst() : exits.getLast();
	}

	private static double along(final Direction way, final Player player) {
		return way.getUnitVec3().dot(player.getLookAngle());
	}

	/** Level ground first, then a step up, then a step down. */
	private static @Nullable BlockPos placeAfter(final Level level, final Track.End end, final BaseRailBlock rail) {
		BlockPos ahead = end.pos().relative(end.onward());
		for (BlockPos pos : new BlockPos[]{ahead, ahead.above(), ahead.below()}) {
			BlockState there = level.getBlockState(pos);
			if (there.canBeReplaced() && there.getFluidState().isEmpty() && rail.defaultBlockState().canSurvive(level, pos)) {
				// Up or down there has to be room to pass.
				boolean passes = pos == ahead || level.getBlockState(pos.getY() > ahead.getY() ? end.pos().above() : ahead).canBeReplaced();
				if (passes) {
					return pos;
				}
			}
		}

		return null;
	}

	/** Breaking a rail while sneaking lifts the whole track, straight into your pockets. */
	static boolean lift(final Level level, final Player player, final BlockPos pos, final BlockState state, final @Nullable BlockEntity entity) {
		if (!BaseRailBlock.isRail(state) || !player.isSecondaryUseActive() || !(level instanceof ServerLevel server)) {
			return true;
		}

		for (BlockPos rail : Track.connected(level, pos, LIFTS)) {
			BlockState there = level.getBlockState(rail);
			if (!level.getEntitiesOfClass(AbstractMinecart.class, new AABB(rail)).isEmpty() || !level.mayInteract(player, rail)) {
				continue;
			}

			ItemStack item = new ItemStack(there.getBlock());
			level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, rail, Block.getId(there));
			// Neighbours would bend toward what is left and drop off slopes one by one.
			level.setBlock(rail, there.getFluidState().createLegacyBlock(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
			if (!player.hasInfiniteMaterials()) {
				player.getInventory().placeItemBackInInventory(item, Prediction.SERVER_ONLY);
			}
		}

		level.gameEvent(player, GameEvent.BLOCK_DESTROY, pos);
		return false;
	}
}
