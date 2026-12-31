package dev.trashpanda.fromashes.food;

import dev.trashpanda.fromashes.climate.Climate;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.MerchantContainer;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Food goes off. Chests do not tick, so food is only brought up to date when somebody carries it or opens the container it is in,
 * for all the time that passed and the temperatures there.
 */
public final class Spoiling {
	/** Absent on food nobody has looked at yet, which counts as fresh from that moment. */
	public static final DataComponentType<Freshness> FRESHNESS = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Ashes.id("freshness"),
		new DataComponentType.Builder<Freshness>().persistent(Freshness.CODEC).networkSynchronized(Freshness.STREAM_CODEC).ignoreSwapAnimation().build());

	/** Days that food lasts when it is warm. The first match counts. */
	private static final Map<TagKey<Item>, Integer> DAYS = new LinkedHashMap<>();
	private static final TagKey<Item> FOREVER = Ashes.itemTag("keeps/forever");
	/** Lies between the food in a chest or a basket. */
	private static final TagKey<Item> KEEPS_PESTS_AWAY = Ashes.itemTag("keeps_pests_away");
	private static final float WITHOUT_PESTS = 0.65F;
	/** What becomes of things that do not rot like food. */
	private static final Map<TagKey<Item>, Item> ENDS = new LinkedHashMap<>();
	private static final int OTHER_FOOD_DAYS = 4;
	private static final int INTERVAL = 20;
	/** Newly gathered food joins food of the same kind that is at most this far gone, and becomes as old. */
	private static final float JOINS = 0.25F;

	/** The container a player had open when we last looked. */
	private static final AttachmentType<Integer> CHECKED_MENU = AttachmentRegistry.create(Ashes.id("checked_menu"));

	static {
		for (int days : new int[]{2, 4, 8, 16, 32}) {
			DAYS.put(Ashes.itemTag("keeps/days_" + days), days);
		}
	}

	private Spoiling() {
	}

	static void initialize() {
		ServerTickEvents.END_LEVEL_TICK.register(level -> {
			if (AshesConfig.get().foodSpoils) {
				level.players().forEach(player -> look(level, player));
			}
		});
	}

	/** Ticks the food lasts when it is warm, or 0 when it never goes off. */
	public static int life(final ItemStack stack) {
		if (stack.isEmpty() || stack.is(FOREVER)) {
			return 0;
		}

		int days = DAYS.entrySet().stream().filter(entry -> stack.is(entry.getKey())).findFirst().map(Map.Entry::getValue)
			.orElse(stack.has(DataComponents.FOOD) ? OTHER_FOOD_DAYS : 0);
		return days * Freshness.DAY;
	}

	/** For things that are no food, but do not last either. How long is in the tags {@code keeps/days_<number>}. */
	public static void becomes(final TagKey<Item> things, final Item end) {
		ENDS.put(things, end);
	}

	private static ItemStack end(final ItemStack stack) {
		Item end = ENDS.entrySet().stream().filter(entry -> stack.is(entry.getKey())).findFirst().map(Map.Entry::getValue).orElse(Foods.ROTTEN_FOOD);
		return new ItemStack(end, Math.min(stack.getCount(), end.getDefaultMaxStackSize()));
	}

	/** For food that is older than the moment you get it. */
	public static void dateFrom(final ItemStack stack, final long clock) {
		if (AshesConfig.get().foodSpoils && life(stack) > 0) {
			stack.set(FRESHNESS, Freshness.fresh(Freshness.period(clock)));
		}
	}

	/** For food made from other food: when that was half gone, so is this. In quarters, so that a batch still stacks. */
	public static ItemStack keepAge(final ItemStack from, final ItemStack made) {
		Freshness freshness = from.get(FRESHNESS);
		int life = life(from);
		int quarters = freshness == null || life == 0 ? 0 : Math.min(3, (int) (4L * freshness.spent() / life));
		if (quarters > 0 && life(made) > 0) {
			made.set(FRESHNESS, new Freshness(life(made) / 4 * quarters, freshness.period()));
		}

		return made;
	}

	/** How far gone it was when somebody last looked. */
	public static Freshness.Stage stage(final ItemStack stack) {
		Freshness freshness = stack.get(FRESHNESS);
		int life = life(stack);
		return freshness == null || life == 0 ? Freshness.Stage.FRESH : freshness.stage(life);
	}

	private static void look(final ServerLevel level, final ServerPlayer player) {
		AbstractContainerMenu menu = player.containerMenu;
		boolean opened = player.getAttachedOrElse(CHECKED_MENU, 0) != menu.containerId;
		boolean regular = (level.getGameTime() + player.getId()) % INTERVAL == 0;
		if (!opened && !regular || player.isSpectator()) {
			return;
		}

		player.setAttached(CHECKED_MENU, menu.containerId);
		Place place = new Place(level, player.blockPosition());
		if (!player.isCreative()) {
			carry(player, place);
		}

		if (menu != player.inventoryMenu) {
			Place store = menu.slots.stream().anyMatch(slot -> !(slot.container instanceof Inventory) && slot.getItem().is(KEEPS_PESTS_AWAY)) ? place.withoutPests() : place;
			for (Slot slot : menu.slots) {
				if (!(slot.container instanceof Inventory || slot.container instanceof ResultContainer || slot.container instanceof CraftingContainer
					|| slot.container instanceof MerchantContainer)) {
					ItemStack before = slot.getItem();
					ItemStack after = age(before, store);
					if (after != before) {
						slot.set(after);
					}
				}
			}
		}
	}

	private static void carry(final ServerPlayer player, final Place place) {
		Inventory inventory = player.getInventory();
		int rotten = 0;
		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			ItemStack before = inventory.getItem(slot);
			if (life(before) == 0) {
				continue;
			}

			if (!before.has(FRESHNESS)) {
				join(inventory, before, place);
				if (before.isEmpty()) {
					continue;
				}
			}

			ItemStack after = age(before, place);
			if (after != before) {
				inventory.setItem(slot, after);
				rotten += after.is(Foods.ROTTEN_FOOD) ? 1 : 0;
			}
		}

		if (rotten > 0) {
			player.sendOverlayMessage(Component.translatable("message.from-ashes.food.rotted"));
		}
	}

	/** Without this, every quarter day of picking berries would fill another slot. */
	private static void join(final Inventory inventory, final ItemStack picked, final Place place) {
		for (int slot = 0; slot < inventory.getContainerSize() && !picked.isEmpty(); slot++) {
			ItemStack other = inventory.getItem(slot);
			Freshness freshness = other.get(FRESHNESS);
			if (freshness == null || !other.is(picked.getItem()) || other.getCount() >= other.getMaxStackSize()) {
				continue;
			}

			ItemStack same = picked.copy();
			same.set(FRESHNESS, freshness);
			if (freshness.after(place.now(), place.rate(freshness.period())).spent() <= JOINS * life(other) && ItemStack.isSameItemSameComponents(same, other)) {
				int moved = Math.min(picked.getCount(), other.getMaxStackSize() - other.getCount());
				other.grow(moved);
				picked.shrink(moved);
			}
		}
	}

	/** Returns the same stack, or a new one when it became something else. */
	private static ItemStack age(final ItemStack stack, final Place place) {
		int life = life(stack);
		if (life == 0) {
			return stack;
		}

		Freshness before = stack.get(FRESHNESS);
		if (before == null) {
			stack.set(FRESHNESS, Freshness.fresh(place.now()));
			return stack;
		}

		if (before.period() == place.now()) {
			return stack;
		}

		Freshness after = before.after(place.now(), place.rate(before.period()));
		if (after.stage(life) == Freshness.Stage.ROTTEN) {
			return end(stack);
		}

		stack.set(FRESHNESS, after);
		return stack;
	}

	/** Where the food is, now. */
	private record Place(ServerLevel level, BlockPos pos, int now, float speed) {
		/** More would not make a difference you could notice. */
		private static final int SAMPLES = 12;

		private Place(final ServerLevel level, final BlockPos pos) {
			this(level, pos, Freshness.period(level.getOverworldClockTime()), 1.0F);
		}

		private Place withoutPests() {
			return new Place(this.level, this.pos, this.now, WITHOUT_PESTS);
		}

		/** The average rate since a period, so a winter in the cellar counts as a winter. */
		private float rate(final int since) {
			int periods = Math.max(1, this.now - since);
			int samples = Math.min(SAMPLES, periods);
			float sum = 0.0F;
			for (int i = 0; i < samples; i++) {
				long clock = (this.now - periods * (long) i / samples) * Freshness.PERIOD;
				sum += Freshness.rate(Climate.temperature(this.level, this.pos, clock));
			}

			return sum / samples * this.speed * (float) AshesConfig.get().spoilSpeed;
		}
	}
}
