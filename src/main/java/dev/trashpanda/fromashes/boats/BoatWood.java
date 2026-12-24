package dev.trashpanda.fromashes.boats;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.Locale;

/** The trees that a boat can be made of. */
public enum BoatWood implements StringRepresentable {
	OAK(Items.OAK_BOAT),
	SPRUCE(Items.SPRUCE_BOAT),
	BIRCH(Items.BIRCH_BOAT),
	JUNGLE(Items.JUNGLE_BOAT),
	ACACIA(Items.ACACIA_BOAT),
	CHERRY(Items.CHERRY_BOAT),
	DARK_OAK(Items.DARK_OAK_BOAT),
	PALE_OAK(Items.PALE_OAK_BOAT),
	MANGROVE(Items.MANGROVE_BOAT),
	POPLAR(Items.POPLAR_BOAT);

	private final Item boat;
	private final TagKey<Block> logs = TagKey.create(Registries.BLOCK, Identifier.withDefaultNamespace(this.getSerializedName() + "_logs"));

	BoatWood(final Item boat) {
		this.boat = boat;
	}

	public Item boat() {
		return this.boat;
	}

	static @Nullable BoatWood of(final BlockState log) {
		return Arrays.stream(values()).filter(wood -> log.is(wood.logs)).findFirst().orElse(null);
	}

	@Override
	public String getSerializedName() {
		return this.name().toLowerCase(Locale.ROOT);
	}
}
