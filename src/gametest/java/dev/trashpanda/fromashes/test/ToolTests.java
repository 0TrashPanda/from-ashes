package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.harvest.Harvesting;
import dev.trashpanda.fromashes.hides.Hides;
import dev.trashpanda.fromashes.material.Material;
import dev.trashpanda.fromashes.material.Materials;
import dev.trashpanda.fromashes.tools.ToolItems;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeType;

import java.util.Arrays;
import java.util.List;

public class ToolTests {
	@GameTest
	public void planksNeedAnAxe(final GameTestHelper helper) {
		helper.assertTrue(craft(helper, new ItemStack(Items.OAK_LOG)).isEmpty(), "planks without an axe");
		ItemStack axe = craft(helper, ToolItems.CELT_HEAD.of(material(helper, "basalt"), 1), new ItemStack(Items.STICK), new ItemStack(Harvesting.CORD));
		CraftingInput input = input(new ItemStack(Items.OAK_LOG), axe);
		ItemStack planks = craft(helper, input);
		helper.assertTrue(planks.is(Items.OAK_PLANKS) && planks.getCount() == 4, "got " + planks);
		ItemStack left = left(helper, input, axe.getItem());
		helper.assertTrue(left.getDamageValue() == 1 && left.has(ToolItems.PARTS), "the axe should come back, worn");
		axe.setDamageValue(axe.getMaxDamage() - 1);
		helper.assertTrue(left(helper, input(new ItemStack(Items.OAK_LOG), axe), axe.getItem()).isEmpty(), "a worn out axe should break");
		helper.succeed();
	}

	@GameTest
	public void anythingSensibleWorks(final GameTestHelper helper) {
		ItemStack bark = new ItemStack(Harvesting.BARK);
		helper.assertTrue(craft(helper, bark, bark, bark).is(Harvesting.CORD), "bark is not twisted into cord");
		CraftingInput carving = input(new ItemStack(Items.STICK), new ItemStack(ToolItems.KNIFE));
		helper.assertTrue(craft(helper, carving).is(ToolItems.DIGGING_STICK) && left(helper, carving, ToolItems.KNIFE).getDamageValue() == 1, "a knife should carve, and only wear");
		ItemStack shard = ToolItems.SHARD.of(material(helper, "flint"), 1);
		helper.assertTrue(craft(helper, new ItemStack(Items.STICK), shard).is(ToolItems.DIGGING_STICK), "a shard does not carve a digging stick");
		helper.assertTrue(craft(helper, new ItemStack(Items.BONE), shard).is(ToolItems.BONE_NEEDLE), "a shard does not carve a needle");
		helper.succeed();
	}

	@GameTest
	public void furIsSewnWithANeedle(final GameTestHelper helper) {
		ItemStack needle = craft(helper, new ItemStack(Items.BONE), new ItemStack(ToolItems.KNIFE));
		helper.assertTrue(needle.is(ToolItems.BONE_NEEDLE), "got " + needle);
		helper.assertTrue(craft(helper, new ItemStack(Hides.PELT), new ItemStack(Harvesting.CORD), needle).is(Hides.FUR_HAT), "no hat");
		helper.assertTrue(craft(helper, new ItemStack(Hides.PELT), new ItemStack(Harvesting.CORD)).isEmpty(), "a hat without a needle");
		ItemStack awl = craft(helper, new ItemStack(Items.BONE), new ItemStack(Items.STICK), new ItemStack(ToolItems.KNIFE));
		helper.assertTrue(craft(helper, new ItemStack(Items.LEATHER), new ItemStack(Items.STRING), awl).is(Items.LEATHER_HELMET), "no leather cap");
		helper.succeed();
	}

	@GameTest
	public void aGoodBindingLastsLonger(final GameTestHelper helper) {
		ItemStack head = ToolItems.SPEAR_HEAD.of(material(helper, "flint"), 1);
		ItemStack[] spears = new ItemStack[3];
		Item[] bindings = {Harvesting.CORD, Items.STRING, BuiltInRegistries.ITEM.getValue(Ashes.id("tendon"))};
		for (int i = 0; i < bindings.length; i++) {
			spears[i] = craft(helper, new ItemStack(Items.STICK), new ItemStack(bindings[i]), head.copy(), new ItemStack(Items.STICK));
			helper.assertTrue(spears[i].is(ToolItems.SPEAR) && spears[i].has(DataComponents.KINETIC_WEAPON), "no spear with " + bindings[i]);
		}

		helper.assertTrue(spears[0].getMaxDamage() < spears[1].getMaxDamage() && spears[1].getMaxDamage() < spears[2].getMaxDamage(),
			Arrays.toString(Arrays.stream(spears).mapToInt(ItemStack::getMaxDamage).toArray()));
		helper.succeed();
	}

	@GameTest
	public void aSpearWounds(final GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 1));
		ItemStack spear = craft(helper, new ItemStack(Items.STICK), new ItemStack(Harvesting.CORD), ToolItems.SPEAR_HEAD.of(material(helper, "flint"), 1), new ItemStack(Items.STICK));
		player.setItemInHand(InteractionHand.MAIN_HAND, spear);
		player.doTick();
		var pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(3, 1, 1));
		float before = pig.getHealth();
		player.stabAttack(EquipmentSlot.MAINHAND, pig, 5.0F, true, true, false);
		helper.assertTrue(pig.getHealth() < before, "the pig is not hurt");
		helper.succeed();
	}

	@GameTest
	public void bowsAndArrowsNeedNoSpiders(final GameTestHelper helper) {
		ItemStack stick = new ItemStack(Items.STICK);
		ItemStack tendon = new ItemStack(BuiltInRegistries.ITEM.getValue(Ashes.id("tendon")));
		ItemStack none = ItemStack.EMPTY;
		helper.assertTrue(craft(helper, CraftingInput.of(3, 3, List.of(none, stick, tendon, stick, none, tendon, none, stick, tendon))).is(Items.BOW), "no bow");
		ItemStack arrows = craft(helper, CraftingInput.of(1, 3, List.of(ToolItems.SHARD.of(material(helper, "obsidian"), 1), stick, new ItemStack(Items.FEATHER))));
		helper.assertTrue(arrows.is(Items.ARROW) && arrows.getCount() == 2, "got " + arrows);
		helper.succeed();
	}

	private static Holder<Material> material(final GameTestHelper helper, final String name) {
		return helper.getLevel().registryAccess().lookupOrThrow(Materials.REGISTRY).getOrThrow(Materials.key(name));
	}

	private static CraftingInput input(final ItemStack... parts) {
		return CraftingInput.of(parts.length, 1, List.of(parts));
	}

	private static ItemStack craft(final GameTestHelper helper, final ItemStack... parts) {
		return craft(helper, input(parts));
	}

	private static ItemStack craft(final GameTestHelper helper, final CraftingInput input) {
		return helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel()).map(recipe -> recipe.value().assemble(input)).orElse(ItemStack.EMPTY);
	}

	private static ItemStack left(final GameTestHelper helper, final CraftingInput input, final Item tool) {
		CraftingRecipe recipe = helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel()).orElseThrow().value();
		return recipe.getRemainingItems(input).stream().filter(stack -> stack.is(tool)).findFirst().orElse(ItemStack.EMPTY);
	}
}
