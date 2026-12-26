package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.butchering.Butchering;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.geology.GeologyBlocks;
import dev.trashpanda.fromashes.geology.Mineral;
import dev.trashpanda.fromashes.geology.Rock;
import dev.trashpanda.fromashes.hides.FrameBlock;
import dev.trashpanda.fromashes.hides.HideStage;
import dev.trashpanda.fromashes.hides.Hides;
import dev.trashpanda.fromashes.kiln.Firing;
import dev.trashpanda.fromashes.kiln.Kilns;
import dev.trashpanda.fromashes.lamp.LampBlock;
import dev.trashpanda.fromashes.lamp.LampBlockEntity;
import dev.trashpanda.fromashes.lamp.Lamps;
import dev.trashpanda.fromashes.pottery.ClayWorkBlock;
import dev.trashpanda.fromashes.pottery.Pottery;
import dev.trashpanda.fromashes.pottery.Shape;
import dev.trashpanda.fromashes.pottery.UnfiredBlock;
import dev.trashpanda.fromashes.refining.Refining;
import dev.trashpanda.fromashes.refining.Washable;
import dev.trashpanda.fromashes.shadows.Shadows;
import dev.trashpanda.fromashes.tools.ToolItems;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/** Whatever comes out of the ground is good for at least two different things. */
public class TwoUsesTests {
	private static final BlockPos AT = new BlockPos(2, 1, 2);
	private static final BlockPos NEXT = new BlockPos(4, 1, 2);
	/** Jobs that are a tag and no recipe. */
	private static final List<String> JOBS = List.of("temper", "loosens_hair", "whitewash", "cures_hides", "lamp_panes", "chisels", "hammerstones", "arrow_points", "axe_stones", "tops_rails");

	@GameTest
	public void everythingFromTheGroundHasTwoUses(final GameTestHelper helper) {
		List<Item> found = new ArrayList<>(List.of(Refining.GRIT, Refining.LIME));
		for (Mineral mineral : Mineral.values()) {
			found.add(Refining.clean(mineral));
		}

		for (Rock rock : Rock.values()) {
			found.add(Refining.dust(rock));
			found.add(GeologyBlocks.chunk(rock));
		}

		for (Item item : found) {
			Set<String> uses = uses(helper, new ItemStack(item));
			helper.assertTrue(uses.size() >= 2, item + " is only good for " + uses);
		}

		helper.succeed();
	}

	private static Set<String> uses(final GameTestHelper helper, final ItemStack stack) {
		Set<String> uses = new TreeSet<>();
		JOBS.stream().filter(job -> stack.is(Ashes.itemTag(job))).forEach(uses::add);
		if (stack.getItem() instanceof Washable) {
			uses.add("washing");
		}

		if (Refining.strike(stack) != null) {
			uses.add("hammering");
		}

		Firing firing = Kilns.firing(stack);
		if (firing != null) {
			uses.add("firing to " + firing.to());
		}

		DyeTests.recipes(helper).stream().filter(recipe -> recipe.placementInfo().ingredients().stream().anyMatch(ingredient -> ingredient.test(stack)))
			.map(recipe -> BuiltInRegistries.ITEM.getKey(recipe.display().getFirst().result().resolveForFirstStack(SlotDisplayContext.fromLevel(helper.getLevel())).getItem()).getPath())
			.map(made -> made.endsWith("_dye") ? "dye" : made).forEach(uses::add);
		return uses;
	}

	@GameTest
	public void theKilnBurnsLimeAndRoastsPyrite(final GameTestHelper helper) {
		for (Item stone : List.of(GeologyBlocks.chunk(Rock.LIMESTONE), Refining.dust(Rock.LIMESTONE), Refining.CALCITE)) {
			Firing firing = Kilns.firing(new ItemStack(stone));
			helper.assertTrue(firing != null && firing.to() == Refining.LIME, stone + " gives " + firing);
			int chunks = firing.count() / (stone == GeologyBlocks.chunk(Rock.LIMESTONE) ? 1 : Refining.PIECES);
			helper.assertTrue(firing.made() == chunks, "more lime than stone: " + firing);
		}

		helper.assertTrue(Kilns.firing(new ItemStack(Refining.PYRITE_CRYSTALS)).to() == Refining.RED_OCHRE, "no ochre");
		helper.succeed();
	}

	@GameTest(maxTicks = 100)
	public void limeLoosensTheHair(final GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 1));
		helper.setBlock(AT, Hides.FRAME.defaultBlockState().setValue(FrameBlock.STAGE, HideStage.RAW));
		hold(player, Refining.LIME, 2);
		helper.useBlock(AT, player);
		helper.assertTrue(player.getMainHandItem().getCount() == 2, "there is flesh on it");
		helper.setBlock(AT, Hides.FRAME.defaultBlockState().setValue(FrameBlock.STAGE, HideStage.FLESHED));
		helper.useBlock(AT, player);
		helper.useBlock(AT, player);
		helper.assertTrue(player.getMainHandItem().getCount() == 1, "it takes " + player.getMainHandItem());
		hold(player, ToolItems.KNIFE, 1);
		// Without lime it takes four times as long.
		helper.startSequence().thenExecuteFor(35, () -> helper.useBlock(AT, player))
			.thenExecute(() -> helper.assertBlockProperty(AT, FrameBlock.STAGE, HideStage.BARE)).thenSucceed();
	}

	@GameTest(maxTicks = 300)
	public void ochreDriesAHide(final GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 1));
		for (BlockPos pos : List.of(AT, NEXT)) {
			helper.setBlock(pos, Hides.FRAME.defaultBlockState().setValue(FrameBlock.STAGE, HideStage.BARE));
			hold(player, Butchering.FAT, 1);
			helper.useBlock(pos, player);
		}

		hold(player, Refining.RED_OCHRE, 2);
		helper.useBlock(AT, player);
		helper.useBlock(AT, player);
		helper.assertTrue(player.getMainHandItem().getCount() == 1, "it takes " + player.getMainHandItem());
		helper.assertBlockProperty(AT, FrameBlock.OCHRED, true);
		helper.runAfterDelay(100, () -> {
			float with = number(helper, AT, "dried");
			float without = number(helper, NEXT, "dried");
			helper.assertTrue(without > 0.0F && Math.abs(with / without - 2.0F) < 0.01F, with + " and " + without);
			change(helper, AT, "dried", 9_599.0F);
			helper.runAfterDelay(45, () -> {
				helper.assertBlockProperty(AT, FrameBlock.STAGE, HideStage.LEATHER);
				helper.assertBlockProperty(AT, FrameBlock.OCHRED, false);
				helper.succeed();
			});
		});
	}

	@GameTest(maxTicks = 500)
	public void grainsInClayDryIt(final GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 1));
		for (BlockPos pos : List.of(AT, NEXT)) {
			helper.setBlock(pos.below(), Blocks.STONE);
			helper.setBlock(pos, Pottery.CLAY_WORK.defaultBlockState().setValue(ClayWorkBlock.CLAY, 6));
		}

		hold(player, Refining.GRIT, 3);
		helper.useBlock(AT, player);
		helper.useBlock(AT, player);
		helper.assertTrue(player.getMainHandItem().getCount() == 2, "it takes " + player.getMainHandItem());
		player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		helper.useBlock(AT, player);
		helper.useBlock(NEXT, player);
		helper.assertBlockProperty(AT, UnfiredBlock.TEMPERED, true);
		helper.assertBlockProperty(NEXT, UnfiredBlock.TEMPERED, false);
		helper.runAfterDelay(400, () -> {
			// Dry at once would mean that it counted the time before it was made.
			helper.assertBlockProperty(NEXT, UnfiredBlock.STAGE, UnfiredBlock.Stage.WET);
			float with = number(helper, AT, "progress");
			float without = number(helper, NEXT, "progress");
			helper.assertTrue(without > 0.0F && with / without > 1.7F && with / without < 2.3F, with + " and " + without);
			helper.setBlock(AT, Pottery.UNFIRED.defaultBlockState().setValue(UnfiredBlock.SHAPE, Shape.POT).setValue(UnfiredBlock.STAGE, UnfiredBlock.Stage.DRY).setValue(UnfiredBlock.TEMPERED, true));
			helper.useBlock(AT, player);
			helper.assertTrue(player.getInventory().contains(stack -> stack.is(Pottery.unfired(Shape.POT)) && stack.has(DataComponents.BLOCK_STATE)), "it forgets the grains");
			helper.succeed();
		});
	}

	@GameTest(environment = "from-ashes-test:rainy_noon", skyAccess = true, maxTicks = 400)
	public void micaKeepsALampBurningInTheRain(final GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 1));
		ServerLevel level = helper.getLevel();
		helper.setBiome(Biomes.PLAINS);
		for (BlockPos pos : List.of(AT, NEXT)) {
			helper.setBlock(pos.below(), Blocks.STONE);
			helper.setBlock(pos, Lamps.LAMP.defaultBlockState().setValue(LampBlock.FAT, 1).setValue(LampBlock.LIT, true));
			change(helper, pos, "left", LampBlockEntity.LUMP);
		}

		hold(player, Refining.MICA, 3);
		helper.useBlock(AT, player);
		helper.assertBlockProperty(AT, LampBlock.SHADED, false);
		hold(player, Refining.MICA, 5);
		helper.useBlock(AT, player);
		helper.useBlock(AT, player);
		helper.assertBlockProperty(AT, LampBlock.SHADED, true);
		helper.assertTrue(player.getMainHandItem().getCount() == 1, "it takes " + player.getMainHandItem());
		helper.startSequence().thenWaitUntil(() -> helper.assertBlockProperty(NEXT, LampBlock.LIT, false)).thenExecute(() -> {
			helper.assertTrue(level.isRainingAt(helper.absolutePos(AT)), "it is dry here");
			helper.assertBlockProperty(AT, LampBlock.LIT, true);
			List<ItemStack> drops = Block.getDrops(helper.getBlockState(AT), level, helper.absolutePos(AT), helper.getBlockEntity(AT, LampBlockEntity.class), null, ItemStack.EMPTY);
			helper.assertTrue(drops.size() == 1 && drops.getFirst().getOrDefault(Lamps.SHADE, false), "the panes are gone: " + drops);
			// The sky clears slowly, and the next tests want light.
			level.setRainLevel(0.0F);
		}).thenSucceed();
	}

	@GameTest
	public void aHangingLodestoneTurnsNorth(final GameTestHelper helper) {
		ItemStack stone = RecipeTests.craft(helper, List.of(new ItemStack(Refining.MAGNETITE), new ItemStack(Items.STRING)));
		helper.assertTrue(stone.is(Shadows.HANGING_LODESTONE), "makes " + stone);
		BlockPos target = stone.get(DataComponents.LODESTONE_TRACKER).target().orElseThrow().pos();
		// Even ten thousand blocks to the east it may not be off by a degree.
		helper.assertTrue(target.getZ() < 0 && Math.toDegrees(Math.atan2(10_000.0, -target.getZ())) < 1.0, "it points at " + target);
		helper.succeed();
	}

	private static void hold(final ServerPlayer player, final Item item, final int count) {
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item, count));
	}

	private static float number(final GameTestHelper helper, final BlockPos pos, final String name) {
		return helper.getLevel().getBlockEntity(helper.absolutePos(pos)).saveCustomOnly(helper.getLevel().registryAccess()).getFloatOr(name, -1.0F);
	}

	private static void change(final GameTestHelper helper, final BlockPos pos, final String name, final float value) {
		var entity = helper.getLevel().getBlockEntity(helper.absolutePos(pos));
		var registries = helper.getLevel().registryAccess();
		CompoundTag tag = entity.saveCustomOnly(registries);
		if (name.equals("left")) {
			tag.putInt(name, (int) value);
			tag.putLong("clock", helper.getLevel().getOverworldClockTime());
		} else {
			tag.putFloat(name, value);
		}

		entity.loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, registries, tag));
	}
}
