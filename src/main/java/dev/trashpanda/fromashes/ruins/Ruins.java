package dev.trashpanda.fromashes.ruins;

import dev.trashpanda.fromashes.carts.Carts;
import dev.trashpanda.fromashes.carts.MineCart;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.core.AshesModule;
import dev.trashpanda.fromashes.fire.Fires;
import dev.trashpanda.fromashes.kiln.KilnBlock;
import dev.trashpanda.fromashes.kiln.Kilns;
import dev.trashpanda.fromashes.refining.Refining;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.biome.v1.ModificationPhase;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.vehicle.minecart.MinecartChest;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FurnaceBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.structure.StructureSet;

/**
 * Nobody lived here before, so new terrain has no buildings. Where the config brings some back, nothing in them is ahead of the
 * player: metal has rusted away or was carried off, and what lies in the chests is of stone, bone and fibre.
 */
public final class Ruins implements AshesModule {
	/** Blocks that are gone from ruins without anything in their place. */
	private static final TagKey<Block> GONE = Ashes.blockTag("gone_from_ruins");
	/** Workplaces of later ages. The same people must have had something simpler before. */
	private static final TagKey<Block> ANVILS = Ashes.blockTag("ruined_anvils");

	@Override
	public void initialize() {
		// Dungeons and desert wells are not structures to the game, but features like trees and lakes.
		BiomeModifications.create(Ashes.id("no_buildings")).add(ModificationPhase.REMOVALS, BiomeSelectors.all(), (biome, context) ->
			biome.getBiome().getGenerationSettings().features().stream()
				.flatMap(HolderSet::stream)
				.flatMap(feature -> feature.unwrapKey().stream())
				.filter(Ruins::isLeftOut)
				.toList()
				.forEach(context.getGenerationSettings()::removeFeature));
		LootTableEvents.MODIFY_DROPS.register(OldThings::replace);
		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			if (!AshesConfig.get().wanderingTraders) {
				server.getGameRules().set(GameRules.SPAWN_WANDERING_TRADERS, false, server);
			}
		});
	}

	/** Whether a kind of structure is built at all in new terrain. */
	public static boolean stands(final Holder<StructureSet> structures) {
		return structures.unwrapKey().map(key -> !isLeftOut(key)).orElse(true);
	}

	private static boolean isLeftOut(final ResourceKey<?> building) {
		return AshesConfig.get().structuresLeftOut.stream().anyMatch(left -> building.identifier().equals(Identifier.tryParse(left)));
	}

	/** What a block of a new ruin looks like by now. */
	public static BlockState aged(final BlockState state) {
		if (!AshesConfig.get().emptyRuins || state.isAir()) {
			return state;
		}

		if (state.getBlock() instanceof BaseRailBlock rail) {
			var shape = state.getValue(rail.getShapeProperty());
			return Carts.WOODEN_RAIL.defaultBlockState().setValue(BlockStateProperties.RAIL_SHAPE, shape)
				.setValue(BlockStateProperties.WATERLOGGED, state.getValue(BlockStateProperties.WATERLOGGED));
		}

		if (state.is(Blocks.FURNACE) || state.is(Blocks.BLAST_FURNACE) || state.is(Blocks.SMOKER)) {
			return Kilns.KILN.defaultBlockState().setValue(KilnBlock.FACING, state.getValue(FurnaceBlock.FACING));
		}

		if (state.is(ANVILS)) {
			return Refining.CRUSHING_STONE.defaultBlockState();
		}

		if (state.is(Blocks.WALL_TORCH) || state.is(Blocks.SOUL_WALL_TORCH) || state.is(Blocks.REDSTONE_WALL_TORCH)) {
			return Fires.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, state.getValue(WallTorchBlock.FACING)).setValue(BlockStateProperties.LIT, false);
		}

		if (state.is(Blocks.TORCH) || state.is(Blocks.SOUL_TORCH)) {
			return Fires.STANDING_TORCH.defaultBlockState().setValue(BlockStateProperties.LIT, false);
		}

		if (!state.is(GONE) && !isCopper(state)) {
			return state;
		}

		boolean wet = state.getValueOrElse(BlockStateProperties.WATERLOGGED, false);
		return isCopper(state) && state.isSolidRender() ? Blocks.TUFF_BRICKS.defaultBlockState() : (wet ? Blocks.WATER : Blocks.AIR).defaultBlockState();
	}

	/** The chest on wheels of an old mine becomes one of ours, with what it held. */
	public static Entity aged(final Entity entity) {
		if (!AshesConfig.get().emptyRuins || !(entity instanceof MinecartChest chest)) {
			return entity;
		}

		MineCart cart = Carts.CART.create(chest.level(), EntitySpawnReason.CHUNK_GENERATION);
		if (cart == null) {
			return entity;
		}

		cart.setInitialPos(chest.getX(), chest.getY(), chest.getZ());
		cart.setContainerLootTable(chest.getContainerLootTable());
		cart.setContainerLootTableSeed(chest.getContainerLootTableSeed());
		return cart;
	}

	private static boolean isCopper(final BlockState state) {
		Identifier name = BuiltInRegistries.BLOCK.getKey(state.getBlock());
		return name.getNamespace().equals("minecraft") && (name.getPath().contains("copper") || name.getPath().contains("lightning_rod"));
	}
}
