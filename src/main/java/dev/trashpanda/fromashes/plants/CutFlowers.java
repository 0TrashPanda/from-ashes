package dev.trashpanda.fromashes.plants;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.food.Spoiling;
import dev.trashpanda.fromashes.growing.Flowers;
import dev.trashpanda.fromashes.preserving.Preserving;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;
import net.minecraft.world.phys.Vec3;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** What a flower gives. Once cut it wilts within days, unless it is dried. */
public final class CutFlowers {
	private static final TagKey<Item> WILTS = Ashes.itemTag("wilts");

	/** What is left of a flower. It burns, it makes a bed softer, and it rots to compost. */
	public static final Item DRY_STALKS = item("dry_stalks");
	/** By the dye they give. The item tags {@code dries/<colour>_flowers} say which flower becomes which. */
	public static final Map<DyeColor, Item> DRIED = new EnumMap<>(DyeColor.class);

	static {
		for (DyeColor color : List.of(DyeColor.WHITE, DyeColor.LIGHT_GRAY, DyeColor.YELLOW, DyeColor.ORANGE, DyeColor.RED, DyeColor.PINK, DyeColor.MAGENTA, DyeColor.BLUE)) {
			DRIED.put(color, item("dried_" + color.getSerializedName() + "_flowers"));
		}
	}

	private CutFlowers() {
	}

	static void initialize() {
		DRIED.forEach((color, dried) -> Preserving.dries("dries/" + color.getSerializedName() + "_flowers", dried, dried));
		Spoiling.becomes(WILTS, DRY_STALKS);
		LootTableEvents.MODIFY_DROPS.register((table, context, drops) -> drop(context, drops));
	}

	/** A withered flower gives no flower. The block is gone from the world by now, but the context still knows it. */
	private static void drop(final LootContext context, final List<ItemStack> drops) {
		BlockState state = context.getOptional(LootContextParams.BLOCK_STATE);
		Vec3 place = context.getOptional(LootContextParams.ORIGIN);
		if (state != null && place != null && !drops.isEmpty() && Flowers.isWithered(context.getLevel(), state, BlockPos.containing(place))) {
			drops.clear();
			drops.add(new ItemStack(DRY_STALKS));
		}
	}

	private static Item item(final String name) {
		return Ashes.item(name, Item::new, new Item.Properties().compostable(ContextIntProviders.COMPOSTABLE_LOW));
	}
}
