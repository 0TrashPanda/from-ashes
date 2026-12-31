package dev.trashpanda.fromashes.client;

import dev.trashpanda.fromashes.client.weather.WeatherClient;
import dev.trashpanda.fromashes.baskets.FishTrapBlockEntity;
import dev.trashpanda.fromashes.carts.CartMenu;
import dev.trashpanda.fromashes.carts.MineCart;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.far.FarLand;
import dev.trashpanda.fromashes.kiln.KilnBlockEntity;
import dev.trashpanda.fromashes.preserving.RackBlockEntity;
import dev.trashpanda.fromashes.refining.CrushingStoneBlockEntity;
import dev.trashpanda.fromashes.refining.Refining;
import dev.trashpanda.fromashes.refining.SluiceBlockEntity;
import dev.trashpanda.fromashes.rivers.Currents;
import dev.trashpanda.fromashes.shadows.ShadowMarkBlockEntity;
import dev.trashpanda.fromashes.shadows.ShadowPostBlockEntity;
import dev.trashpanda.fromashes.tools.ThrownSpear;
import dev.trashpanda.fromashes.youngtrees.FallingTree;
import dev.trashpanda.fromashes.traps.TrapBlockEntity;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.BlockColorRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSources;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.core.Registry;

import java.util.List;

public class FromAshesClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		Registry.register(BuiltInClientRegistries.ITEM_TINT_SOURCE_TYPE, Ashes.id("material"), MaterialTint.CODEC);
		BlockEntityRendererProvider<TrapBlockEntity, BaitRenderer.State> bait = BaitRenderer::new;
		Registry.register(BuiltInClientRegistries.BLOCK_ENTITY_RENDERER, Ashes.id("trap"), bait);
		BlockEntityRendererProvider<RackBlockEntity, RackRenderer.State> rack = RackRenderer::new;
		Registry.register(BuiltInClientRegistries.BLOCK_ENTITY_RENDERER, Ashes.id("drying_rack"), rack);
		BlockEntityRendererProvider<FishTrapBlockEntity, FishTrapRenderer.State> fishTrap = FishTrapRenderer::new;
		Registry.register(BuiltInClientRegistries.BLOCK_ENTITY_RENDERER, Ashes.id("fish_trap"), fishTrap);
		BlockEntityRendererProvider<CrushingStoneBlockEntity, HeapRenderer.State> crushingStone = HeapRenderer::new;
		Registry.register(BuiltInClientRegistries.BLOCK_ENTITY_RENDERER, Ashes.id("crushing_stone"), crushingStone);
		BlockEntityRendererProvider<SluiceBlockEntity, HeapRenderer.State> sluice = HeapRenderer::new;
		Registry.register(BuiltInClientRegistries.BLOCK_ENTITY_RENDERER, Ashes.id("sluice"), sluice);
		BlockEntityRendererProvider<KilnBlockEntity, HeapRenderer.State> kiln = HeapRenderer::new;
		Registry.register(BuiltInClientRegistries.BLOCK_ENTITY_RENDERER, Ashes.id("kiln"), kiln);
		BlockEntityRendererProvider<ShadowPostBlockEntity, ShadowRenderer.State> shadow = context -> new ShadowRenderer();
		Registry.register(BuiltInClientRegistries.BLOCK_ENTITY_RENDERER, Ashes.id("shadow_post"), shadow);
		BlockEntityRendererProvider<ShadowMarkBlockEntity, MarkRenderer.State> mark = context -> new MarkRenderer();
		Registry.register(BuiltInClientRegistries.BLOCK_ENTITY_RENDERER, Ashes.id("shadow_mark"), mark);
		BlockColorRegistry.register(List.of(BlockTintSources.water()), Refining.SLUICE);
		EntityRendererProvider<MineCart> cart = MineCartRenderer::new;
		Registry.register(BuiltInClientRegistries.ENTITY_RENDERER, Ashes.id("mine_cart"), cart);
		ModelLayerRegistry.registerModelLayer(MineCartRenderer.LAYER, MineCartRenderer::createLayer);
		EntityRendererProvider<ThrownSpear> spear = ThrownSpearRenderer::new;
		Registry.register(BuiltInClientRegistries.ENTITY_RENDERER, Ashes.id("thrown_spear"), spear);
		EntityRendererProvider<FallingTree> falling = FallingTreeRenderer::new;
		Registry.register(BuiltInClientRegistries.ENTITY_RENDERER, Ashes.id("falling_young_tree"), falling);
		MenuScreens.ScreenConstructor<CartMenu, CartScreen> cartScreen = CartScreen::new;
		Registry.register(BuiltInClientRegistries.MENU_SCREEN, Ashes.id("mine_cart"), cartScreen);
		HaulingClient.register();
		KnappingScreen.register();
		FireClient.register();
		WildAnimalRenderer.register("red_deer", true, false, 0, 0.7F);
		WildAnimalRenderer.register("wild_boar", false, false, 2, 0.65F);
		WildAnimalRenderer.register("hare", false, true, 0, 0.25F);
		WildAnimalRenderer.register("squirrel", false, true, 0, 0.18F);
		WildAnimalRenderer.register("partridge", false, false, 0, 0.22F);
		WildAnimalRenderer.register("wood_pigeon", false, false, 0, 0.2F);
		WildAnimalRenderer.register("duck", true, false, 0, 0.25F);
		WildAnimalRenderer.register("goose", false, false, 0, 0.35F);
		WildAnimalRenderer.register("brown_bear", false, false, 0, 0.9F);
		WildAnimalRenderer.register("lynx", false, true, 0, 0.45F);
		WildAnimalRenderer.register("wolverine", false, false, 0, 0.45F);
		WildAnimalRenderer.register("moose", true, false, 0, 1.3F);
		ServerSettingsClient.register();
		BodyHud.register();
		ThirstClient.register();
		FoodClient.register();
		DyeClient.register();
		PlantsClient.register();
		WoodsClient.register();
		ThoughtClient.register();
		Squint.register();
		LeafSeasons.register();
		FlowerSeasons.register();
		BushyLeaves.register();
		SnowAround.register();
		Waterfalls.register();
		ThinSmoke.register();
		PotParticles.register();
		MeshModel.register();
		Spark.register();
		Wisp.register();
		Breath.register();
		if (FarLand.isDrawn()) {
			FarSeasons.register();
		}

		GroundTextures.register();
		Currents.shownIn(() -> Minecraft.getInstance().level);
		WeatherClient.register();
	}
}
