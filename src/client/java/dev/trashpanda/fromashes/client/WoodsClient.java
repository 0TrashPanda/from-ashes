package dev.trashpanda.fromashes.client;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.woods.Wood;
import dev.trashpanda.fromashes.woods.Woods;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.object.boat.BoatModel;
import net.minecraft.client.renderer.entity.BoatRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.Registry;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;

/** Vanilla's boats in the texture of each wood. */
final class WoodsClient {
	private WoodsClient() {
	}

	static void register() {
		for (Wood wood : Woods.all()) {
			// The renderer finds the texture by the name of the layer.
			ModelLayerLocation layer = new ModelLayerLocation(Ashes.id("boat/" + wood.name()), "main");
			ModelLayerRegistry.registerModelLayer(layer, BoatModel::createBoatModel);
			EntityRendererProvider<AbstractBoat> boat = context -> new BoatRenderer(context, layer);
			Registry.register(BuiltInClientRegistries.ENTITY_RENDERER, Ashes.id(wood.name() + "_boat"), boat);

			ModelLayerLocation chestLayer = new ModelLayerLocation(Ashes.id("chest_boat/" + wood.name()), "main");
			ModelLayerRegistry.registerModelLayer(chestLayer, BoatModel::createChestBoatModel);
			EntityRendererProvider<AbstractBoat> chestBoat = context -> new BoatRenderer(context, chestLayer);
			Registry.register(BuiltInClientRegistries.ENTITY_RENDERER, Ashes.id(wood.name() + "_chest_boat"), chestBoat);
		}
	}
}
