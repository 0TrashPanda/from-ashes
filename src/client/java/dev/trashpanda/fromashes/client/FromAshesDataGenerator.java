package dev.trashpanda.fromashes.client;

import net.fabricmc.fabric.api.datagen.v1.DataGeneratorEntrypoint;
import net.fabricmc.fabric.api.datagen.v1.FabricDataGenerator;

public class FromAshesDataGenerator implements DataGeneratorEntrypoint {
	@Override
	public void onInitializeDataGenerator(final FabricDataGenerator generator) {
		var pack = generator.createPack();
		pack.addProvider(AshesJsonProvider::new);
		pack.addProvider(WoodJsonProvider::new);
		pack.addProvider(ThoughtProvider::new);
		pack.addProvider(GuideProvider::new);
	}
}
