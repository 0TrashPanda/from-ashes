package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.core.Conditions;
import dev.trashpanda.fromashes.disease.Diseases;
import dev.trashpanda.fromashes.food.Foods;
import dev.trashpanda.fromashes.harvest.Harvesting;
import dev.trashpanda.fromashes.thirst.Drinking;
import dev.trashpanda.fromashes.thirst.Thirst;
import dev.trashpanda.fromashes.thirst.WaterQuality;
import dev.trashpanda.fromashes.warmth.Warmth;
import dev.trashpanda.fromashes.wounds.Wounds;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;

import java.util.List;
import java.util.stream.IntStream;

public class DiseaseTests {
	@GameTest
	public void badFoodAndPondWaterUpsetYourStomach(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		for (int i = 0; i < 40; i++) {
			new ItemStack(Items.COOKED_BEEF).finishUsingItem(helper.getLevel(), player);
			Thirst.drink(player, WaterQuality.CLEAN, 6);
			Thirst.drink(player, WaterQuality.FRESH, 6);
		}

		helper.assertTrue(!player.hasEffect(Diseases.STOMACH_SICKNESS), "good food made ill");
		for (int i = 0; i < 40; i++) {
			new ItemStack(Foods.ROTTEN_FOOD).finishUsingItem(helper.getLevel(), player);
		}

		int before = left(player, Diseases.STOMACH_SICKNESS);
		helper.assertTrue(before > 0, "rotten food is fine");
		Thirst.drink(player, WaterQuality.CLEAN, 6);
		helper.assertTrue(left(player, Diseases.STOMACH_SICKNESS) < before - 2_000, "clean water does not help");
		before = left(player, Diseases.STOMACH_SICKNESS);
		new ItemStack(Diseases.MADDER_TEA).finishUsingItem(helper.getLevel(), player);
		helper.assertTrue(left(player, Diseases.STOMACH_SICKNESS) < before - 5_000, "madder tea does not help");
		player.removeEffect(Diseases.STOMACH_SICKNESS);
		for (int i = 0; i < 40; i++) {
			Thirst.drink(player, WaterQuality.STILL, 6);
		}

		helper.assertTrue(player.hasEffect(Diseases.STOMACH_SICKNESS), "pond water is fine");
		helper.succeed();
	}

	@GameTest(maxTicks = 100)
	public void anInfectionGetsWorseAndHerbsHelp(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		player.addEffect(Conditions.quiet(Diseases.INFECTION, 30, 0));
		helper.onEachTick(player::doTick);
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTrue(step(player, Diseases.INFECTION) == 1, "it does not get worse"))
			.thenExecute(() -> {
				ItemStack poultices = new ItemStack(Wounds.POULTICE, 3);
				poultices.finishUsingItem(helper.getLevel(), player);
				helper.assertTrue(step(player, Diseases.INFECTION) == 0, "herbs do not help");
				poultices.finishUsingItem(helper.getLevel(), player);
				helper.assertTrue(step(player, Diseases.INFECTION) == -1 && poultices.getCount() == 1, "it cannot be cured");
			})
			.thenSucceed();
	}

	@GameTest(maxTicks = 100)
	public void poppyTeaDullsPainAndNothingElse(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		new ItemStack(Diseases.POPPY_TEA).finishUsingItem(helper.getLevel(), player);
		helper.assertTrue(!player.hasEffect(Diseases.PAIN_DULLED), "there is no pain to dull");
		player.addEffect(Conditions.quiet(Wounds.FRACTURE, 20_000, 1));
		double limping = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
		new ItemStack(Diseases.POPPY_TEA).finishUsingItem(helper.getLevel(), player);
		helper.assertTrue(player.hasEffect(Diseases.PAIN_DULLED) && player.getAttributeValue(Attributes.MOVEMENT_SPEED) > limping, "it still hurts as much");
		helper.assertTrue(left(player, Wounds.FRACTURE) == 20_000 && step(player, Wounds.FRACTURE) == 1, "tea does not mend bones");
		player.removeEffect(Wounds.FRACTURE);
		helper.onEachTick(player::doTick);
		helper.succeedWhen(() -> helper.assertTrue(!player.hasEffect(Diseases.PAIN_DULLED), "faster than a healthy person"));
	}

	@GameTest
	public void otherTeasHelpToo(final GameTestHelper helper) {
		for (Item tea : List.of(Diseases.YARROW_TEA, Diseases.PEONY_TEA)) {
			ServerPlayer player = player(helper);
			player.addEffect(Conditions.quiet(Diseases.INFECTION, MobEffectInstance.INFINITE_DURATION, 2));
			new ItemStack(tea).finishUsingItem(helper.getLevel(), player);
			helper.assertTrue(player.hasEffect(Diseases.FEVER_DOWN), tea + " does not ease a fever");
		}

		ServerPlayer player = player(helper);
		player.addEffect(Conditions.quiet(Diseases.STOMACH_SICKNESS, 12_000, 0));
		player.addEffect(Conditions.quiet(Diseases.CHILL, 24_000, 0));
		new ItemStack(Diseases.BARLEY_WATER).finishUsingItem(helper.getLevel(), player);
		new ItemStack(Diseases.ICELAND_MOSS_TEA).finishUsingItem(helper.getLevel(), player);
		helper.assertTrue(left(player, Diseases.STOMACH_SICKNESS) <= 6_000 && left(player, Diseases.CHILL) <= 12_000, "barley water or moss tea does nothing");
		helper.succeed();
	}

	@GameTest(maxTicks = 100)
	public void willowBarkTakesTheHarmOutOfAFever(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		player.addEffect(Conditions.quiet(Diseases.INFECTION, MobEffectInstance.INFINITE_DURATION, 2));
		new ItemStack(Diseases.WILLOW_TEA).finishUsingItem(helper.getLevel(), player);
		helper.assertTrue(player.hasEffect(Diseases.FEVER_DOWN) && step(player, Diseases.INFECTION) == 2, "the tea does nothing, or cures it");
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void aWoundLeftOpenCanGetInfected(final GameTestHelper helper) {
		List<ServerPlayer> players = IntStream.range(0, 20).mapToObj(i -> player(helper)).toList();
		players.forEach(player -> player.addEffect(Conditions.quiet(Wounds.BLEEDING, 15, 1)));
		helper.onEachTick(() -> players.forEach(ServerPlayer::doTick));
		helper.startSequence().thenIdle(30).thenExecute(() -> {
			long infected = players.stream().filter(player -> player.hasEffect(Diseases.INFECTION)).count();
			helper.assertTrue(infected > 0 && infected < 20, infected + " of 20 are infected");
		}).thenSucceed();
	}

	@GameTest
	public void needleTeaIsMadeFromCleanWaterAndWarms(final GameTestHelper helper) {
		ItemStack needles = new ItemStack(Harvesting.CONIFER_NEEDLES);
		var recipes = helper.getLevel().recipeAccess();
		var clean = CraftingInput.of(3, 1, List.of(Drinking.bowlOf(WaterQuality.CLEAN), needles, needles));
		var pond = CraftingInput.of(3, 1, List.of(Drinking.bowlOf(WaterQuality.STILL), needles, needles));
		helper.assertTrue(recipes.getRecipeFor(RecipeType.CRAFTING, pond, helper.getLevel()).isEmpty(), "tea from pond water");
		ItemStack tea = recipes.getRecipeFor(RecipeType.CRAFTING, clean, helper.getLevel()).orElseThrow().value().assemble(clean);
		helper.assertTrue(tea.is(Diseases.NEEDLE_TEA), "no tea");
		ServerPlayer player = player(helper);
		Warmth.set(player, -0.5F, 0.0F);
		ItemStack left = tea.finishUsingItem(helper.getLevel(), player);
		helper.assertTrue(left.is(Items.BOWL) && Warmth.of(player) > -0.4F, "the bowl is gone or the tea is cold");
		helper.succeed();
	}

	private static int left(final ServerPlayer player, final Holder<MobEffect> effect) {
		MobEffectInstance instance = player.getEffect(effect);
		return instance == null ? 0 : instance.getDuration();
	}

	private static int step(final ServerPlayer player, final Holder<MobEffect> effect) {
		MobEffectInstance instance = player.getEffect(effect);
		return instance == null ? -1 : instance.getAmplifier();
	}

	private static ServerPlayer player(final GameTestHelper helper) {
		helper.setBlock(new BlockPos(2, 0, 2), Blocks.STONE);
		return TestPlayers.survival(helper, new BlockPos(2, 1, 2));
	}
}
