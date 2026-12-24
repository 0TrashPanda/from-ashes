package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.tools.ToolItems;
import dev.trashpanda.fromashes.wounds.Wounds;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

public class WoundTests {
	@GameTest
	public void aFallBreaksABoneAndASplintHelps(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		double healthy = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
		ServerPlayer lucky = player(helper);
		lucky.hurtServer(helper.getLevel(), lucky.damageSources().fall(), 4.0F);
		helper.assertTrue(!lucky.hasEffect(Wounds.FRACTURE), "a small fall breaks bones");
		player.hurtServer(helper.getLevel(), player.damageSources().fall(), 7.0F);
		double broken = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
		int before = player.getEffect(Wounds.FRACTURE).getDuration();
		helper.assertTrue(broken < 0.7 * healthy, "a broken leg does not slow you");

		ItemStack splints = new ItemStack(Wounds.SPLINT, 2);
		player.setItemInHand(InteractionHand.MAIN_HAND, splints);
		splints.finishUsingItem(helper.getLevel(), player);
		helper.assertTrue(splints.getCount() == 1 && player.getAttributeValue(Attributes.MOVEMENT_SPEED) > broken && player.getEffect(Wounds.FRACTURE).getDuration() <= before / 2, "the splint does nothing");
		splints.finishUsingItem(helper.getLevel(), player);
		helper.assertTrue(splints.getCount() == 1, "a second splint is wasted");
		helper.succeed();
	}

	@GameTest
	public void aDeepWoundNeedsABandage(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		player.hurtServer(helper.getLevel(), player.damageSources().source(DamageTypes.ARROW), 8.0F);
		helper.assertTrue(strength(player, Wounds.BLEEDING) == 2 && strength(player, Wounds.DEEP_WOUND) == 1 && player.getMaxHealth() == 14.0F, "max health " + player.getMaxHealth());
		ItemStack bandage = new ItemStack(Wounds.BANDAGE);
		ServerPlayer friend = player(helper);
		friend.setItemInHand(InteractionHand.MAIN_HAND, bandage);
		bandage.interactLivingEntity(friend, player, InteractionHand.MAIN_HAND);
		helper.assertTrue(strength(player, Wounds.BLEEDING) == -1 && strength(player, Wounds.DEEP_WOUND) == 0 && player.getMaxHealth() == 17.0F, "still bad: " + player.getMaxHealth());
		helper.assertTrue(friend.getMainHandItem().isEmpty(), "the bandage is not used up");
		helper.succeed();
	}

	@GameTest(maxTicks = 220)
	public void aCutAnimalKeepsBleeding(final GameTestHelper helper) {
		ServerPlayer hunter = player(helper);
		hunter.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ToolItems.KNIFE));
		for (int x = 3; x <= 5; x++) {
			helper.setBlock(new BlockPos(x, 0, 3), Blocks.STONE);
		}

		var cow = helper.spawnWithNoFreeWill(EntityTypes.COW, new BlockPos(4, 1, 3));
		cow.hurtServer(helper.getLevel(), cow.damageSources().playerAttack(hunter), 6.0F);
		var golem = helper.spawnWithNoFreeWill(EntityTypes.SKELETON, new BlockPos(5, 1, 3));
		golem.hurtServer(helper.getLevel(), golem.damageSources().playerAttack(hunter), 5.0F);
		helper.assertTrue(strength(cow, Wounds.BLEEDING) == 1 && !golem.hasEffect(Wounds.BLEEDING), "the wrong one bleeds");
		float after = cow.getHealth();
		helper.succeedWhen(() -> helper.assertTrue(cow.getHealth() < after, "it does not lose blood"));
	}

	@GameTest(maxTicks = 450)
	public void healingIsSlowAndStopsWhileBleeding(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		ServerPlayer bleeding = player(helper);
		player.setHealth(10.0F);
		bleeding.setHealth(10.0F);
		player.addEffect(new MobEffectInstance(Wounds.MENDING, 2_000));
		bleeding.addEffect(new MobEffectInstance(Wounds.MENDING, 2_000));
		bleeding.addEffect(new MobEffectInstance(Wounds.BLEEDING, 599));
		helper.onEachTick(() -> {
			player.doTick();
			bleeding.doTick();
		});
		helper.startSequence()
			.thenIdle(100)
			.thenExecute(() -> helper.assertTrue(player.getHealth() <= 11.0F, "vanilla heals too: " + player.getHealth()))
			.thenIdle(300)
			.thenExecute(() -> {
				helper.assertTrue(player.getHealth() > 10.0F, "nothing heals");
				helper.assertTrue(bleeding.getHealth() <= 10.0F, "heals while bleeding");
			})
			.thenSucceed();
	}

	private static int strength(final LivingEntity entity, final Holder<MobEffect> effect) {
		MobEffectInstance instance = entity.getEffect(effect);
		return instance == null ? -1 : instance.getAmplifier();
	}

	private static ServerPlayer player(final GameTestHelper helper) {
		helper.setBlock(new BlockPos(2, 0, 2), Blocks.STONE);
		return TestPlayers.survival(helper, new BlockPos(2, 1, 2));
	}
}
