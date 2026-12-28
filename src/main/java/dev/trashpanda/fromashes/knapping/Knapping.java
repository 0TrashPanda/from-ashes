package dev.trashpanda.fromashes.knapping;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesModule;
import dev.trashpanda.fromashes.core.Hints;
import dev.trashpanda.fromashes.geology.LooseRockBlock;
import dev.trashpanda.fromashes.material.Material;
import dev.trashpanda.fromashes.material.Materials;
import dev.trashpanda.fromashes.tools.ToolItems;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Breaking a rock on the ground with a tough stone in your hand. Rocks that take a sharp edge also flake well, so flint and
 * obsidian give shards reliably, while granite mostly just breaks.
 */
public final class Knapping implements AshesModule {
	/** Stones you can strike with. */
	public static final TagKey<Item> HAMMERSTONES = Ashes.itemTag("hammerstones");
	/** Those of antler. They press flakes off where stone smashes, but only from rock that flakes well anyway. */
	public static final TagKey<Item> SOFT_HAMMERS = Ashes.itemTag("soft_hammers");
	private static final float FLAKES_WELL = 0.6F;
	private static final float TOO_SOFT = 0.3F;
	private static final float CORE_SURVIVES = 0.5F;
	private static final float CORE_SURVIVES_SOFT = 0.75F;
	private static final float HAMMERSTONE_BREAKS = 0.6F;

	@Override
	public void initialize() {
		HandKnapping.initialize();
		PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, blockEntity) -> {
			if (level instanceof ServerLevel serverLevel && !player.isCreative()
				&& state.getBlock() instanceof LooseRockBlock && player.getMainHandItem().is(HAMMERSTONES)) {
				strike(serverLevel, player, pos, state);
				return false;
			}

			return true;
		});
	}

	/** One blow that has broken through the rock. */
	public static void strike(final ServerLevel level, final Player player, final BlockPos pos, final BlockState state) {
		RandomSource random = level.getRandom();
		Holder<Material> core = new ItemStack(state.getBlock()).get(Materials.MATERIAL);
		if (core == null) {
			return;
		}

		float flaking = core.value().sharpness();
		boolean soft = player.getMainHandItem().is(SOFT_HAMMERS);
		boolean fine = soft && flaking >= FLAKES_WELL;
		if (flaking >= ToolItems.MIN_USEFUL_SHARPNESS && random.nextFloat() < (soft && !fine ? TOO_SOFT * flaking : flaking)) {
			Block.popResource(level, pos, ToolItems.SHARD.of(core, (fine ? 2 : 1) + random.nextInt(2)));
		} else if (flaking < ToolItems.MIN_USEFUL_SHARPNESS) {
			Hints.say(player, "knapping.crumbles");
		}

		if (random.nextFloat() >= (fine ? CORE_SURVIVES_SOFT : CORE_SURVIVES)) {
			level.destroyBlock(pos, false, player);
		} else {
			// The client already removed the rock.
			level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
		}

		wear(level, player, player.getMainHandItem());
	}

	private static void wear(final ServerLevel level, final Player player, final ItemStack hammerstone) {
		Holder<Material> material = hammerstone.get(Materials.MATERIAL);
		if (hammerstone.has(DataComponents.MAX_DAMAGE)) {
			hammerstone.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
		} else if (material != null && level.getRandom().nextFloat() < (1.0F - material.value().toughness()) * HAMMERSTONE_BREAKS) {
			hammerstone.consume(1, player);
			Hints.say(player, "hammerstone_broke");
		}
	}
}
