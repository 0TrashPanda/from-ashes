package dev.trashpanda.fromashes.fire;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesModule;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;

/** Making fire, keeping it and carrying it around. */
public final class Fires implements AshesModule {
	/** Anything with an open flame that a torch can be held into. */
	public static final TagKey<Block> OPEN_FLAMES = Ashes.blockTag("open_flames");

	public static final StandingTorchBlock STANDING_TORCH = Ashes.block("torch", StandingTorchBlock::new, torchProperties());
	public static final BurningWallTorchBlock WALL_TORCH = Ashes.block("wall_torch", BurningWallTorchBlock::new,
		torchProperties().overrideDescription("block.from-ashes.torch"));

	public static final TorchItem LIT_TORCH = Ashes.item("lit_torch", properties -> new TorchItem(STANDING_TORCH, WALL_TORCH, true, properties),
		new Item.Properties().durability(BurningTorch.LIFE_SECONDS));
	public static final TorchItem TORCH = Ashes.item("torch", properties -> new TorchItem(STANDING_TORCH, WALL_TORCH, false, properties), new Item.Properties());
	/** Two sticks. Anyone can make it, and it takes patience. */
	public static final FireStarterItem HAND_DRILL = Ashes.item("hand_drill", properties -> new FireStarterItem(properties, 120, 0.25F, false),
		new Item.Properties().durability(24));
	public static final FireStarterItem BOW_DRILL = Ashes.item("bow_drill", properties -> new FireStarterItem(properties, 70, 0.55F, false),
		new Item.Properties().durability(64));
	public static final FireStarterItem FLINT_AND_PYRITE = Ashes.item("flint_and_pyrite", properties -> new FireStarterItem(properties, 40, 0.45F, true),
		new Item.Properties().durability(96));

	@Override
	public void initialize() {
		UseBlockCallback.EVENT.register(Fires::use);
	}

	private static InteractionResult use(final Player player, final Level level, final InteractionHand hand, final BlockHitResult hit) {
		if (player.isSpectator()) {
			return InteractionResult.PASS;
		}

		BlockPos pos = hit.getBlockPos();
		BlockState state = level.getBlockState(pos);
		ItemStack held = player.getItemInHand(hand);
		// Sneaking still places the torch or the log against the fire.
		if (player.isSecondaryUseActive() && !held.isEmpty()) {
			return InteractionResult.PASS;
		}

		if (held.is(TORCH) && burns(state)) {
			return lightHeldTorch(level, player, hand);
		}

		if (held.is(LIT_TORCH) && (BurningTorch.canLight(state) || Kindling.canLight(state))) {
			return lightWithTorch(level, player, pos, state);
		}

		if (!state.is(BlockTags.CAMPFIRES) || !(level.getBlockEntity(pos) instanceof CampfireBlockEntity campfire)) {
			return InteractionResult.PASS;
		}

		return tend(level, player, hand, pos, state, campfire, held);
	}

	private static InteractionResult tend(final Level level, final Player player, final InteractionHand hand, final BlockPos pos, final BlockState state,
		final CampfireBlockEntity campfire, final ItemStack held) {
		if (held.isEmpty()) {
			if (hand != InteractionHand.MAIN_HAND || !player.getOffhandItem().isEmpty()) {
				return InteractionResult.PASS;
			}

			if (!level.isClientSide()) {
				player.sendOverlayMessage(Campfires.describe(campfire));
			}

			return InteractionResult.SUCCESS;
		}

		if (Campfires.fuelOf(held) > 0) {
			if (level instanceof ServerLevel server) {
				Campfires.feed(server, pos, campfire, player, held);
			}

			return InteractionResult.SUCCESS;
		}

		if (held.is(Campfires.TINDER) && CampfireBlock.canLight(state)) {
			if (level instanceof ServerLevel server && !Campfires.relight(server, pos, state, campfire, player, held)) {
				player.sendOverlayMessage(Campfires.message("cold"));
			}

			return InteractionResult.SUCCESS;
		}

		return InteractionResult.PASS;
	}

	private static boolean burns(final BlockState state) {
		return state.is(OPEN_FLAMES) && state.getValueOrElse(BlockStateProperties.LIT, true);
	}

	static InteractionResult lightHeldTorch(final Level level, final Player player, final InteractionHand hand) {
		if (!level.isClientSide()) {
			player.setItemInHand(hand, ItemUtils.createFilledResult(player.getItemInHand(hand), player, new ItemStack(LIT_TORCH)));
			level.playSound(null, player.blockPosition(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.3F, 1.5F);
		}

		return InteractionResult.SUCCESS;
	}

	private static InteractionResult lightWithTorch(final Level level, final Player player, final BlockPos pos, final BlockState state) {
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}

		if (Kindling.canLight(state)) {
			var problem = Kindling.problem(level, pos);
			if (problem != null) {
				player.sendOverlayMessage(problem);
				return InteractionResult.SUCCESS;
			}

			Kindling.light((ServerLevel) level, pos, player);
		} else {
			level.setBlock(pos, state.setValue(BurningTorch.LIT, true), Block.UPDATE_ALL_IMMEDIATE);
			level.gameEvent(player, GameEvent.BLOCK_CHANGE, pos);
		}

		level.playSound(null, pos, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.3F, 1.4F);
		return InteractionResult.SUCCESS;
	}

	private static BlockBehaviour.Properties torchProperties() {
		return BlockBehaviour.Properties.of().noCollision().instabreak().lightLevel(BurningTorch::light)
			.sound(BlockSoundSets.WOOD).pushReaction(PushReaction.POPPED).randomTicks().noLootTable();
	}
}
