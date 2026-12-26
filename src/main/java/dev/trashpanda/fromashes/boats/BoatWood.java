package dev.trashpanda.fromashes.boats;

import dev.trashpanda.fromashes.core.Ashes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.Locale;

/** The trees that a boat can be made of. */
public enum BoatWood implements StringRepresentable {
	OAK(Identifier.DEFAULT_NAMESPACE),
	SPRUCE(Identifier.DEFAULT_NAMESPACE),
	BIRCH(Identifier.DEFAULT_NAMESPACE),
	JUNGLE(Identifier.DEFAULT_NAMESPACE),
	ACACIA(Identifier.DEFAULT_NAMESPACE),
	CHERRY(Identifier.DEFAULT_NAMESPACE),
	DARK_OAK(Identifier.DEFAULT_NAMESPACE),
	PALE_OAK(Identifier.DEFAULT_NAMESPACE),
	MANGROVE(Identifier.DEFAULT_NAMESPACE),
	POPLAR(Identifier.DEFAULT_NAMESPACE),
	WALNUT(Ashes.MOD_ID),
	OLIVE(Ashes.MOD_ID),
	FRUITWOOD(Ashes.MOD_ID),
	SWEET_CHERRY(Ashes.MOD_ID),
	DATE_PALM(Ashes.MOD_ID),
	PINE(Ashes.MOD_ID),
	BEECH(Ashes.MOD_ID),
	ASH(Ashes.MOD_ID),
	WILLOW(Ashes.MOD_ID),
	LIME(Ashes.MOD_ID),
	MAPLE(Ashes.MOD_ID),
	ALDER(Ashes.MOD_ID),
	YEW(Ashes.MOD_ID),
	HOLM_OAK(Ashes.MOD_ID),
	LAUREL(Ashes.MOD_ID),
	EBONY(Ashes.MOD_ID);

	private final Identifier boat;
	private final TagKey<Block> logs;

	/** The boat and the tag with the logs have the name of the wood. */
	BoatWood(final String namespace) {
		this.boat = Identifier.fromNamespaceAndPath(namespace, this.getSerializedName() + "_boat");
		this.logs = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(namespace, this.getSerializedName() + "_logs"));
	}

	public Item boat() {
		return BuiltInRegistries.ITEM.getValue(this.boat);
	}

	static @Nullable BoatWood of(final BlockState log) {
		return Arrays.stream(values()).filter(wood -> log.is(wood.logs)).findFirst().orElse(null);
	}

	@Override
	public String getSerializedName() {
		return this.name().toLowerCase(Locale.ROOT);
	}
}
