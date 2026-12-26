package dev.trashpanda.fromashes.tools;

import dev.trashpanda.fromashes.core.Hints;
import dev.trashpanda.fromashes.material.Materials;
import net.minecraft.core.HolderLookup;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.Level;

/** A stick with a hook that holds the end of a spear: a longer arm, so the spear leaves it much faster than any hand could throw it. */
public final class AtlatlItem extends Item {
	/** A shorter swing than this is no throw. */
	private static final int SHORTEST_SWING = 8;
	private static final float FULL_SWING = 25.0F;
	/** Slower than an arrow, but a spear is much heavier. */
	static final float FULL_SPEED = 2.5F;
	private static final float SPREAD = 1.5F;

	AtlatlItem(final Properties properties) {
		super(properties);
	}

	/** The spear that would fly next: the one in the other hand, or else the first one carried. */
	public static ItemStack findSpear(final Player player) {
		for (InteractionHand hand : InteractionHand.values()) {
			if (player.getItemInHand(hand).is(ToolItems.SPEAR)) {
				return player.getItemInHand(hand);
			}
		}

		Inventory inventory = player.getInventory();
		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			if (inventory.getItem(slot).is(ToolItems.SPEAR)) {
				return inventory.getItem(slot);
			}
		}

		return player.hasInfiniteMaterials() ? flintSpear(player.registryAccess()) : ItemStack.EMPTY;
	}

	static ItemStack flintSpear(final HolderLookup.Provider registries) {
		var materials = registries.lookupOrThrow(Materials.REGISTRY);
		return ToolItems.SPEAR.assemble(new ToolParts(materials.getOrThrow(Materials.key("flint")), materials.getOrThrow(Materials.key("wood")),
			materials.getOrThrow(Materials.key("plant_fibre"))));
	}

	@Override
	public InteractionResult use(final Level level, final Player player, final InteractionHand hand) {
		if (findSpear(player).isEmpty()) {
			Hints.say(player, "atlatl.no_spear");
			return InteractionResult.FAIL;
		}

		player.startUsingItem(hand);
		return InteractionResult.CONSUME;
	}

	@Override
	public ItemUseAnimation getUseAnimation(final ItemStack stack) {
		return ItemUseAnimation.TRIDENT;
	}

	@Override
	public int getUseDuration(final ItemStack stack, final LivingEntity user) {
		return 72_000;
	}

	@Override
	public boolean releaseUsing(final ItemStack stack, final Level level, final LivingEntity entity, final int remaining) {
		int held = this.getUseDuration(stack, entity) - remaining;
		if (held < SHORTEST_SWING || !(entity instanceof Player player)) {
			return false;
		}

		ItemStack spear = findSpear(player);
		if (spear.isEmpty()) {
			return false;
		}

		if (level instanceof ServerLevel server) {
			ThrownSpear thrown = Projectile.spawnProjectileFromRotation(ThrownSpear::new, server, spear.consumeAndReturn(1, player), player, 0.0F, FULL_SPEED * power(held), SPREAD);
			if (player.hasInfiniteMaterials()) {
				thrown.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
			}

			level.playSound(null, thrown, SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 0.8F, 0.85F);
			player.swing(player.getUsedItemHand(), SwingAnimation.DEFAULT, true);
			stack.hurtAndBreak(1, player, player.getUsedItemHand());
		}

		player.awardStat(Stats.ITEM_USED.get(this));
		return true;
	}

	/** Like drawing a bow: slow at first, and no more to gain after a full swing. */
	static float power(final int held) {
		float share = held / FULL_SWING;
		return Math.min(1.0F, (share * share + share * 2.0F) / 3.0F);
	}
}
