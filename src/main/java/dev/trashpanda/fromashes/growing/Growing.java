package dev.trashpanda.fromashes.growing;

import dev.trashpanda.fromashes.climate.Climate;
import dev.trashpanda.fromashes.climate.Drying;
import dev.trashpanda.fromashes.climate.Season;
import dev.trashpanda.fromashes.climate.SeasonEvents;
import dev.trashpanda.fromashes.climate.Seasons;
import dev.trashpanda.fromashes.climate.SnowAndIce;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.core.AshesModule;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.dispenser.DispenseBehaviorIds;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;

/** Plants follow the year. How warm it is decides, so the hot south grows all year and the far north hardly ever. */
public final class Growing implements AshesModule {
	/** Stands still in the cold. */
	public static final TagKey<Block> SEASONAL = Ashes.blockTag("grows_in_warmth");
	/** Dies in the frost, so it has to be in before winter. */
	public static final TagKey<Block> TENDER = Ashes.blockTag("killed_by_frost");

	/** Grows when other crops still sleep, but not in great heat. */
	private static final TagKey<Block> HARDY = Ashes.blockTag("grows_in_cold");
	/** Needs a warm summer to grow at all. */
	private static final TagKey<Block> HEAT_LOVING = Ashes.blockTag("grows_in_heat");
	private static final TagKey<Block> FEEDS_SOIL = Ashes.blockTag("feeds_the_soil");

	public static final WitheredCropBlock WITHERED = Ashes.block("withered_crop", WitheredCropBlock::new,
		BlockBehaviour.Properties.of().noCollision().instabreak().sound(BlockSoundSets.CROP).pushReaction(PushReaction.POPPED));

	/** What a composter makes. It feeds a field as bone meal does, but there is no bone in it. */
	public static final BoneMealItem COMPOST = Ashes.item("compost", BoneMealItem::new, new Item.Properties().dispensed(DispenseBehaviorIds.BONE_MEAL));

	/** Vanilla's crops are ripe within two days. A season only means something when they take a good part of it. */
	private static final float CROPS = 1.0F / 3.0F;
	private static final float RICH_SOIL = 1.5F;
	private static final float FIRE = 12.0F;
	private static final float FROST = 1.0F;
	private static final float HOT = 20.0F;

	/** While a chunk catches up, the moment that is being made up for. Only used on the server thread. */
	private static Long pretended;

	@Override
	public void initialize() {
		Soil.register();
		Registry.register(BuiltInRegistries.BLOCK_STATE_PROVIDER_TYPE, Ashes.id("of_the_year"), OfTheYearProvider.CODEC);
		Registry.register(BuiltInRegistries.BLOCK_PREDICATE_TYPE, Ashes.id("climate_suits"), ClimateSuitsPredicate.TYPE);
		Registry.register(BuiltInRegistries.BLOCK_PREDICATE_TYPE, Ashes.id("year_average"), YearAveragePredicate.TYPE);
		SnowAndIce.fallsThrough(Foliage::isBare);
		SeasonEvents.RETURN.register(CatchUp::grow);
		SeasonEvents.COLUMN.register(WildPlants::tick);
		UseBlockCallback.EVENT.register(Growing::look);
		PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, entity) -> {
			Soil.forget(level, pos);
			// Peas and lentils leave the field better than they found it.
			if (level instanceof ServerLevel server && state.is(FEEDS_SOIL) && state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state) && level.getBlockState(pos.below()).is(BlockTags.GROWS_CROPS)) {
				Soil.enrich(server, pos.below());
			}
		});
	}

	/** Decides about a random tick of a plant. False: nothing happens this time. */
	public static boolean mayGrow(final BlockState state, final ServerLevel level, final BlockPos pos, final RandomSource random) {
		// Those know their own year, and have to notice winter too.
		if (!AshesConfig.get().seasonalGrowth || state.getBlock() instanceof YearlyPlant) {
			return true;
		}

		if (state.is(Blocks.SWEET_BERRY_BUSH) && !mayBear(state, level, pos)) {
			return false;
		}

		float celsius = temperature(level, pos);
		if (celsius < FROST && state.is(TENDER)) {
			level.setBlockAndUpdate(pos, WITHERED.defaultBlockState());
			return false;
		}

		float speed = speed(state, celsius);
		if (state.is(BlockTags.CROPS)) {
			speed *= CROPS * (float) AshesConfig.get().cropSpeed * (isOnRichSoil(level, pos) ? RICH_SOIL : 1.0F);
		}

		return random.nextFloat() < speed;
	}

	private static float speed(final BlockState plant, final float celsius) {
		return plant.is(HARDY) ? GrowthMath.speedOfHardy(celsius) : plant.is(HEAT_LOVING) ? GrowthMath.speedOfHeatLoving(celsius) : GrowthMath.speed(celsius);
	}

	private static boolean isOnRichSoil(final ServerLevel level, final BlockPos crop) {
		BlockPos soil = Soil.under(level, crop);
		return soil != null && Soil.isRich(level, soil, clock(level));
	}

	public static boolean isTooCold(final ServerLevel level, final BlockPos pos) {
		return AshesConfig.get().seasonalGrowth && GrowthMath.speed(temperature(level, pos)) <= 0.0F;
	}

	static Season season(final ServerLevel level) {
		return Seasons.at(level, clock(level)).season();
	}

	static void pretend(final Long clock) {
		pretended = clock;
	}

	/** The average of the day. A fire next to a plant helps it, as it does in a greenhouse. */
	private static float temperature(final ServerLevel level, final BlockPos pos) {
		return Climate.allDay(level, pos, clock(level)) + (Drying.isByTheFire(level, pos) ? FIRE : 0.0F);
	}

	static long clock(final ServerLevel level) {
		return pretended != null ? pretended : level.getOverworldClockTime();
	}

	/** Tells whoever just planted something that nothing will come of it for now. */
	public static void planted(final Level level, final BlockPos pos, final BlockState state, final Player player) {
		if (level instanceof ServerLevel server && state.is(SEASONAL) && AshesConfig.get().seasonalGrowth) {
			float celsius = temperature(server, pos);
			if (speed(state, celsius) <= 0.0F) {
				player.sendOverlayMessage(Component.translatable("message.from-ashes.growing.planted_" + (celsius > HOT ? "hot" : "cold")));
			}
		}
	}

	/** An empty hand feels how a crop or a flower is doing. Bone meal and compost tell what came of them. */
	private static InteractionResult look(final Player player, final Level level, final InteractionHand hand, final BlockHitResult hit) {
		BlockPos pos = hit.getBlockPos();
		BlockState state = level.getBlockState(pos);
		ItemStack held = player.getItemInHand(hand);
		if (hand != InteractionHand.MAIN_HAND || player.isSpectator()) {
			return InteractionResult.PASS;
		}

		if (held.getItem() instanceof BoneMealItem) {
			if (level instanceof ServerLevel server && AshesConfig.get().seasonalGrowth && (state.getBlock() instanceof BonemealableBlock || Soil.under(level, pos) != null)) {
				String refusal = Soil.refusal(server, pos);
				player.sendOverlayMessage(Component.translatable("message.from-ashes.soil." + (refusal == null ? "fed" : refusal)));
			}

			return InteractionResult.PASS;
		}

		if (held.isEmpty() && Flowers.isWithered(level, state, pos)) {
			if (level instanceof ServerLevel) {
				player.sendOverlayMessage(Component.translatable("message.from-ashes.growing.withered"));
			}

			return InteractionResult.SUCCESS;
		}

		if (!held.isEmpty() || !state.is(BlockTags.CROPS)) {
			return InteractionResult.PASS;
		}

		if (level instanceof ServerLevel server) {
			MutableComponent message = Component.translatable("message.from-ashes.growing." + howIsIt(state, server, pos));
			player.sendOverlayMessage(isOnRichSoil(server, pos) ? message.append(" ").append(Component.translatable("message.from-ashes.soil.rich")) : message);
		}

		return InteractionResult.SUCCESS;
	}

	private static String howIsIt(final BlockState state, final ServerLevel level, final BlockPos pos) {
		if (state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state)) {
			return "ripe";
		}

		if (!AshesConfig.get().seasonalGrowth) {
			return "growing";
		}

		float celsius = temperature(level, pos);
		float speed = speed(state, celsius);
		return celsius > HOT && speed < 0.75F ? "hot" : speed <= 0.0F ? "cold" : speed < 0.75F ? "slow" : "growing";
	}

	/** Bushes blossom in spring, bear in summer and autumn, and lose their berries in winter. */
	private static boolean mayBear(final BlockState bush, final ServerLevel level, final BlockPos pos) {
		int age = bush.getValue(SweetBerryBushBlock.AGE);
		Season season = season(level);
		if (season == Season.WINTER && age > 1) {
			level.setBlockAndUpdate(pos, bush.setValue(SweetBerryBushBlock.AGE, 1));
			return false;
		}

		return age == 0 || season == Season.SUMMER || season == Season.AUTUMN;
	}
}
