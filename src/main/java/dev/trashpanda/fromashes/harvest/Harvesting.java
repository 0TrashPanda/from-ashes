package dev.trashpanda.fromashes.harvest;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesModule;
import dev.trashpanda.fromashes.core.CuttingTools;
import dev.trashpanda.fromashes.core.HandPicked;
import dev.trashpanda.fromashes.core.Hints;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.Foods;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** What hands can and cannot do, and the plants you gather with them. */
public final class Harvesting implements AshesModule {
	public static final TagKey<Block> BREAKABLE_BY_HAND = Ashes.blockTag("breakable_by_hand");
	/** Plants that give fibre when cut. */
	public static final TagKey<Block> FIBRE_PLANTS = Ashes.blockTag("fibre_plants");
	/** Plants that come off in one piece with a sharp edge, and give nothing otherwise. Vanilla wants shears for them. */
	public static final TagKey<Block> CUT_WHOLE = Ashes.blockTag("cut_whole");
	private static final TagKey<Block> CONIFERS = Ashes.blockTag("conifers");

	public static final Item PLANT_FIBRE = Ashes.item("plant_fibre", Item::new, new Item.Properties());
	public static final Item CORD = Ashes.item("cord", Item::new, new Item.Properties());

	/** Good for tea and as tinder. */
	public static final Item CONIFER_NEEDLES = Ashes.item("conifer_needles", Item::new, new Item.Properties().compostable(ContextIntProviders.COMPOSTABLE_LOW));

	/** Comes off a log that is stripped with an axe. It holds the tannin for brown and black. */
	public static final Item BARK = Ashes.item("bark", Item::new, new Item.Properties().compostable(ContextIntProviders.COMPOSTABLE_LOW));

	/** Honey from a full hive, without glass. Otherwise the same as vanilla's bottle. */
	public static final Item HONEY_BOWL = Ashes.item("honey_bowl", Item::new, new Item.Properties().stacksTo(1)
		.food(Foods.HONEY_BOTTLE, Consumables.HONEY_BOTTLE).usingConvertsTo(Items.BOWL));

	private static final List<TagKey<Block>> NEEDS_TOOL = List.of(
		BlockTags.MINEABLE_WITH_AXE, BlockTags.MINEABLE_WITH_PICKAXE, BlockTags.MINEABLE_WITH_SHOVEL, BlockTags.MINEABLE_WITH_HOE
	);
	private static final float FIBRE_CHANCE = 0.5F;
	private static final float STICK_CHANCE = 0.2F;
	private static final float NEEDLES_CHANCE = 0.4F;

	@Override
	public void initialize() {
		AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) -> {
			if (player.isCreative() || player.isSpectator() || canBreak(player.getMainHandItem(), level.getBlockState(pos))) {
				return InteractionResult.PASS;
			}

			player.swing(hand, SwingAnimation.DEFAULT, false);
			Hints.say(player, "harvest." + whyNot(player.getMainHandItem(), level.getBlockState(pos)));
			return InteractionResult.FAIL;
		});
		PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) -> {
			if (level instanceof ServerLevel serverLevel && !player.isCreative()) {
				gather(serverLevel, player, pos, state);
			}
		});
	}

	/** Blocks that belong to a kind of tool need that tool, except for a few soft ones. */
	public static boolean canBreak(final ItemStack held, final BlockState state) {
		return state.canBeReplaced()
			|| state.is(BREAKABLE_BY_HAND)
			|| NEEDS_TOOL.stream().noneMatch(state::is)
			|| held.isCorrectToolForDrops(state);
	}

	private static String whyNot(final ItemStack held, final BlockState state) {
		if (held.getDestroySpeed(state) > 1.0F) {
			return "too_hard";
		}

		return state.is(BlockTags.MINEABLE_WITH_AXE) ? "needs_axe" : state.is(BlockTags.MINEABLE_WITH_PICKAXE) ? "needs_hammer"
			: state.is(BlockTags.MINEABLE_WITH_SHOVEL) ? "needs_digging_stick" : "needs_edge";
	}

	private static void gather(final ServerLevel level, final Player player, final BlockPos pos, final BlockState state) {
		ItemStack held = player.getMainHandItem();
		Vec3 middle = Vec3.atCenterOf(pos);
		if ((state.is(FIBRE_PLANTS) || state.is(CUT_WHOLE)) && held.is(CuttingTools.TAG)) {
			if (state.is(CUT_WHOLE)) {
				HandPicked.drop(level, pos, new ItemStack(state.getBlock()), player, middle);
			} else if (level.getRandom().nextFloat() < FIBRE_CHANCE) {
				HandPicked.drop(level, pos, new ItemStack(PLANT_FIBRE), player, middle);
			}

			// Plants break at once, which vanilla counts as no use of the tool.
			CuttingTools.wear(held, player);
		} else if (state.is(BlockTags.LEAVES)) {
			if (level.getRandom().nextFloat() < STICK_CHANCE) {
				HandPicked.drop(level, pos, new ItemStack(Items.STICK), player, middle);
			}

			if (state.is(CONIFERS) && level.getRandom().nextFloat() < NEEDLES_CHANCE) {
				HandPicked.drop(level, pos, new ItemStack(CONIFER_NEEDLES), player, middle);
			}
		}
	}
}
