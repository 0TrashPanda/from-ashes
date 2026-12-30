package dev.trashpanda.fromashes.fire;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesModule;
import dev.trashpanda.fromashes.core.FireStates;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.advancements.triggers.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.dispenser.DispenseBehaviorIds;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.RecipePropertySet;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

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
	public static final FireStarterItem HAND_DRILL = Ashes.item("hand_drill", properties -> new FireStarterItem(properties, 120, 0.25F, Strokes.PALMS),
		new Item.Properties().durability(24));
	public static final FireStarterItem BOW_DRILL = Ashes.item("bow_drill", properties -> new FireStarterItem(properties, 70, 0.55F, Strokes.BOW),
		new Item.Properties().durability(64));
	public static final FireStarterItem FLINT_AND_PYRITE = Ashes.item("flint_and_pyrite", properties -> new FireStarterItem(properties, 40, 0.45F, Strokes.STRIKE),
		new Item.Properties().durability(96));

	/** Flies off when flint hits pyrite. */
	public static final SimpleParticleType SPARK = Registry.register(BuiltInRegistries.PARTICLE_TYPE, Ashes.id("spark"), FabricParticleTypes.simple());

	/** A thin thread of smoke from tinder that is not burning yet. */
	public static final SimpleParticleType WISP = Registry.register(BuiltInRegistries.PARTICLE_TYPE, Ashes.id("wisp"), FabricParticleTypes.simple());

	/** What is left of wood. It keeps embers for a night, feeds a field like bone meal, and loosens the hair of a hide. */
	public static final AshItem WOOD_ASH = Ashes.item("wood_ash", AshItem::new, new Item.Properties().dispensed(DispenseBehaviorIds.BONE_MEAL));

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

		if (state.is(BlockTags.CAMPFIRES) && level.getBlockEntity(pos) instanceof CampfireBlockEntity campfire) {
			return tend(level, player, hand, pos, state, campfire, held);
		}

		return liesAsTinder(state) && isPlainStick(held) ? layOn(level, player, pos, state, held) : InteractionResult.PASS;
	}

	private static InteractionResult tend(final Level level, final Player player, final InteractionHand hand, final BlockPos pos, final BlockState state,
		final CampfireBlockEntity campfire, final ItemStack held) {
		if (held.isEmpty()) {
			if (hand != InteractionHand.MAIN_HAND || !player.getOffhandItem().isEmpty()) {
				return InteractionResult.PASS;
			}

			if (level instanceof ServerLevel server) {
				if (player.isSecondaryUseActive() && !state.getValue(CampfireBlock.LIT)) {
					Campfires.takeApart(server, pos, campfire, player);
				} else if (!Campfires.blow(server, pos, campfire, player)) {
					player.sendOverlayMessage(Campfires.describe(campfire));
				}
			}

			return InteractionResult.SUCCESS;
		}

		if (held.is(WOOD_ASH) && (state.getValue(CampfireBlock.LIT) || FireStates.glows(state))) {
			if (level instanceof ServerLevel server) {
				Campfires.cover(server, pos, campfire, player, held);
			}

			return InteractionResult.SUCCESS;
		}

		if (Campfires.kindOf(held) != null) {
			if (level instanceof ServerLevel server) {
				Campfires.feed(server, pos, campfire, player, held);
			}

			return InteractionResult.SUCCESS;
		}

		// Water goes over bare embers, not into them to boil.
		if (Campfires.endsEmbers(state, campfire, held)) {
			return InteractionResult.PASS;
		}

		// Food has nothing to lie on yet.
		Look look = Campfires.look(campfire);
		return look != null && !look.carriesFood() && level.recipeAccess().propertySet(RecipePropertySet.CAMPFIRE_INPUT).test(held) ? InteractionResult.FAIL : InteractionResult.PASS;
	}

	/** Dry leaves and dry grass on the ground are tinder where they lie. */
	private static boolean liesAsTinder(final BlockState state) {
		return !state.hasBlockEntity() && new ItemStack(state.getBlock()).is(Campfires.TINDER);
	}

	private static boolean isPlainStick(final ItemStack held) {
		return !(held.getItem() instanceof BlockItem) && Campfires.kindOf(held) == Pile.Kind.KINDLING;
	}

	private static InteractionResult layOn(final Level level, final Player player, final BlockPos pos, final BlockState litter, final ItemStack stick) {
		if (!canLieAt(level, pos) || !player.mayUseItemAt(pos, Direction.UP, stick) || !level.mayInteract(player, pos)) {
			return InteractionResult.PASS;
		}

		if (level instanceof ServerLevel server) {
			CampfireBlockEntity campfire = Campfires.start(server, pos, fireplace(level, pos, player));
			if (campfire != null) {
				Campfires.feed(server, pos, campfire, null, new ItemStack(litter.getBlock()));
				Campfires.feed(server, pos, campfire, player, stick);
				CriteriaTriggers.PLACED_BLOCK.trigger((ServerPlayer) player, pos, stick);
			}
		}

		return InteractionResult.SUCCESS;
	}

	/** Lays tinder on the ground, which is how every fire begins. Asked after the block had its turn, so nothing that takes bark or fibre is in the way. */
	public static InteractionResult lay(final UseOnContext context) {
		ItemStack tinder = context.getItemInHand();
		if (!tinder.is(Campfires.TINDER) || context.getClickedFace() != Direction.UP) {
			return InteractionResult.PASS;
		}

		Level level = context.getLevel();
		Player player = context.getPlayer();
		BlockPos clicked = context.getClickedPos();
		BlockPos pos = level.getBlockState(clicked).canBeReplaced() ? clicked : clicked.above();
		if (!level.getBlockState(pos).canBeReplaced() || !canLieAt(level, pos) || player != null && !player.mayUseItemAt(pos, Direction.UP, tinder)) {
			return InteractionResult.PASS;
		}

		if (level instanceof ServerLevel server) {
			CampfireBlockEntity campfire = Campfires.start(server, pos, fireplace(level, pos, player));
			if (campfire != null) {
				ItemStack laid = tinder.copy();
				Campfires.feed(server, pos, campfire, player, tinder);
				if (player instanceof ServerPlayer builder) {
					CriteriaTriggers.PLACED_BLOCK.trigger(builder, pos, laid);
				}
			}
		}

		return InteractionResult.SUCCESS;
	}

	private static boolean canLieAt(final Level level, final BlockPos pos) {
		return level.getFluidState(pos).isEmpty() && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
	}

	private static BlockState fireplace(final Level level, final BlockPos pos, final @Nullable Player player) {
		return Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false).setValue(FireStates.SIZE, 1)
			.setValue(CampfireBlock.SIGNAL_FIRE, level.getBlockState(pos.below()).is(Blocks.HAY_BLOCK))
			.setValue(CampfireBlock.FACING, player == null ? Direction.NORTH : player.getDirection());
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
			var problem = Kindling.problem(level, pos, true);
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
