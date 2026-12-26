package dev.trashpanda.fromashes.cooking;

import dev.trashpanda.fromashes.core.BlockNoises;
import dev.trashpanda.fromashes.core.Rough;
import dev.trashpanda.fromashes.thirst.Vessels;
import dev.trashpanda.fromashes.thirst.WaterQuality;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.ArrayList;
import java.util.List;

/** What is in a cooking pot. First water, then food or dye stuffs; or only water, to boil it. */
public final class CookingPotBlockEntity extends BlockEntity {
	/** Four bowls. */
	static final int ROOM = 4 * Vessels.BOWL;
	/** For each bowl of water. */
	private static final int INGREDIENTS_PER_BOWL = 2;
	/** Ticks. */
	static final int COOKS = 1_200;
	static final int BOILS = 600;
	private static final int INTERVAL = 20;
	private static final int BUBBLES = 200;

	private int water;
	private WaterQuality quality = WaterQuality.CLEAN;
	private final List<ItemStack> ingredients = new ArrayList<>();
	private int progress;
	/** One bowl of what is ready. */
	private ItemStack stew = ItemStack.EMPTY;
	private int salt;
	/** What the dye bath gave. */
	private final List<ItemStack> dyes = new ArrayList<>();

	public CookingPotBlockEntity(final BlockPos pos, final BlockState state) {
		super(Cooking.POT_ENTITY, pos, state);
	}

	static boolean takes(final ItemStack held) {
		return Vessels.amount(held) > 0 || Vessels.room(held) > 0 || Stew.isIngredient(held) || DyeBath.isDyeStuff(held);
	}

	void use(final ServerLevel level, final Player player, final ItemStack held) {
		if (!this.dyes.isEmpty()) {
			this.takeDyes(player);
		} else if (!this.stew.isEmpty()) {
			this.serve(level, player, held);
		} else if (this.salt > 0 && this.water == 0) {
			this.takeSalt(player);
		} else if (held.isEmpty()) {
			if (player.isSecondaryUseActive()) {
				this.takeBack(level, player);
			} else {
				this.describe(player);
			}
		} else if (Stew.isIngredient(held) || DyeBath.isDyeStuff(held)) {
			this.add(level, player, held);
		} else if (Vessels.amount(held) > 0 && this.water < ROOM && !player.isSecondaryUseActive()) {
			this.pour(level, player, held);
		} else if (this.water > 0 && this.ingredients.isEmpty()) {
			int taken = Vessels.fill(player, InteractionHand.MAIN_HAND, this.quality, this.water);
			this.water -= taken;
			this.noise(level, taken > 0 ? SoundEvents.BOTTLE_FILL : null);
		} else {
			this.describe(player);
		}

		this.update(level);
	}

	private void serve(final ServerLevel level, final Player player, final ItemStack held) {
		if (!held.is(Items.BOWL)) {
			say(player, "ready", this.water / Vessels.BOWL);
			return;
		}

		player.setItemInHand(InteractionHand.MAIN_HAND, ItemUtils.createFilledResult(held, player, this.stew.copy()));
		this.water -= Vessels.BOWL;
		if (this.water < Vessels.BOWL) {
			this.water = 0;
			this.stew = ItemStack.EMPTY;
		}

		this.noise(level, SoundEvents.BOTTLE_FILL);
	}

	private void takeDyes(final Player player) {
		this.dyes.forEach(dye -> player.getInventory().placeItemBackInInventory(dye, Prediction.SERVER_ONLY));
		this.dyes.clear();
		this.water = 0;
	}

	/** Nobody eats from a dye bath. */
	private boolean isDyeBath() {
		return !this.ingredients.isEmpty() && DyeBath.isDyeStuff(this.ingredients.getFirst());
	}

	private void takeSalt(final Player player) {
		player.getInventory().placeItemBackInInventory(new ItemStack(Cooking.SALT, this.salt), Prediction.SERVER_ONLY);
		this.salt = 0;
		this.progress = 0;
	}

	private void add(final ServerLevel level, final Player player, final ItemStack held) {
		if (this.water < Vessels.BOWL) {
			say(player, "needs_water");
		} else if (this.quality == WaterQuality.SALT) {
			say(player, "too_salty");
		} else if (!this.ingredients.isEmpty() && this.isDyeBath() != DyeBath.isDyeStuff(held)) {
			say(player, "apart");
		} else if (this.ingredients.size() >= this.roomForFood()) {
			say(player, this.water < ROOM ? "too_thick" : "full");
		} else {
			// The rest needs a little longer again.
			this.progress = this.ingredients.isEmpty() ? 0 : this.progress * this.ingredients.size() / (this.ingredients.size() + 1);
			this.ingredients.add(held.consumeAndReturn(1, player));
			this.noise(level, SoundEvents.PLAYER_SPLASH);
			say(player, "added", this.ingredients.size(), this.roomForFood());
		}
	}

	private int roomForFood() {
		return INGREDIENTS_PER_BOWL * (this.water / Vessels.BOWL);
	}

	private void pour(final ServerLevel level, final Player player, final ItemStack held) {
		WaterQuality added = Vessels.quality(held) == WaterQuality.SNOW ? WaterQuality.STILL : Vessels.quality(held);
		if (added == WaterQuality.SALT && !this.ingredients.isEmpty()) {
			say(player, "too_salty");
			return;
		}

		int poured = Vessels.pourOut(player, InteractionHand.MAIN_HAND, ROOM - this.water);
		if (poured == 0) {
			say(player, "full");
			return;
		}

		this.quality = this.water == 0 ? added : this.quality.mixedWith(added);
		this.progress = this.progress * this.water / (this.water + poured);
		this.water += poured;
		this.noise(level, SoundEvents.BOTTLE_EMPTY);
		this.describe(player);
	}

	private void takeBack(final ServerLevel level, final Player player) {
		if (!this.ingredients.isEmpty()) {
			player.getInventory().placeItemBackInInventory(this.ingredients.removeLast(), Prediction.SERVER_ONLY);
		} else if (this.water > 0) {
			this.water = 0;
			this.progress = 0;
			this.noise(level, SoundEvents.BOTTLE_EMPTY);
		} else {
			say(player, "empty");
		}
	}

	private void describe(final Player player) {
		if (this.water == 0) {
			say(player, "empty");
		} else if (!this.ingredients.isEmpty()) {
			say(player, !this.isHot() ? "cold" : this.isDyeBath() ? "simmering" : "cooking", Rough.progress(this.progress / (float) COOKS));
		} else {
			say(player, "water." + this.quality.getSerializedName(), this.water / Vessels.BOWL);
		}
	}

	static void tick(final Level world, final BlockPos pos, final BlockState state, final CookingPotBlockEntity pot) {
		if (world instanceof ServerLevel level && (level.getGameTime() + pos.asLong()) % INTERVAL == 0 && pot.water > 0 && pot.stew.isEmpty() && pot.dyes.isEmpty()) {
			pot.heat(level);
			pot.update(level);
		}
	}

	private void heat(final ServerLevel level) {
		if (!this.isHot()) {
			return;
		}

		this.progress += INTERVAL;
		if (!this.ingredients.isEmpty()) {
			if (this.progress >= COOKS) {
				if (this.isDyeBath()) {
					this.dyes.addAll(DyeBath.simmer(this.ingredients));
				} else {
					this.stew = Stew.cook(level, this.ingredients, this.water / Vessels.BOWL);
				}

				this.ingredients.clear();
				this.progress = 0;
				BlockNoises.place(level, this.worldPosition, Blocks.DECORATED_POT, 0.6F, 0.9F);
			}
		} else if (this.progress >= BOILS) {
			if (this.quality == WaterQuality.SALT) {
				this.water = Math.max(0, this.water - Vessels.BOWL);
				this.salt++;
				this.progress = this.water > 0 ? BUBBLES : 0;
			} else {
				this.quality = WaterQuality.CLEAN;
				this.progress = BOILS;
			}
		}
	}

	private boolean isHot() {
		BlockState below = this.level.getBlockState(this.worldPosition.below());
		return below.is(BlockTags.CAMPFIRES) && below.getValueOrElse(CampfireBlock.LIT, false);
	}

	private void update(final ServerLevel level) {
		DyeColor color = this.isDyeBath() ? DyeBath.color(this.ingredients.getFirst()) : this.dyes.isEmpty() ? null : this.dyes.getFirst().get(DataComponents.DYE);
		CookingPotBlock.Content content = color != null ? CookingPotBlock.Content.DYE : !this.stew.isEmpty() ? CookingPotBlock.Content.STEW : !this.ingredients.isEmpty() ? CookingPotBlock.Content.RAW
			: this.water > 0 ? CookingPotBlock.Content.WATER : this.salt > 0 ? CookingPotBlock.Content.SALT : CookingPotBlock.Content.NOTHING;
		BlockState state = this.getBlockState();
		BlockState now = state.setValue(CookingPotBlock.CONTENT, content)
			.setValue(CookingPotBlock.COLOR, color == null ? DyeColor.WHITE : color)
			.setValue(CookingPotBlock.BOILING, this.water > 0 && this.stew.isEmpty() && this.dyes.isEmpty() && this.progress >= BUBBLES && this.isHot());
		if (now != state) {
			level.setBlock(this.worldPosition, now, Block.UPDATE_ALL);
		}

		this.setChanged();
	}

	private void noise(final ServerLevel level, final SoundEvent sound) {
		if (sound != null) {
			level.playSound(null, this.worldPosition, sound, SoundSource.BLOCKS, 0.5F, 0.8F);
		}
	}

	private static void say(final Player player, final String message, final Object... values) {
		player.sendOverlayMessage(Component.translatable("message.from-ashes.cooking." + message, values));
	}

	@Override
	public void preRemoveSideEffects(final BlockPos pos, final BlockState state) {
		if (this.level != null) {
			this.ingredients.forEach(ingredient -> Block.popResource(this.level, pos, ingredient));
			this.ingredients.clear();
			this.dyes.forEach(dye -> Block.popResource(this.level, pos, dye));
			this.dyes.clear();
			if (this.salt > 0) {
				Block.popResource(this.level, pos, new ItemStack(Cooking.SALT, this.salt));
				this.salt = 0;
			}
		}
	}

	@Override
	protected void saveAdditional(final ValueOutput output) {
		super.saveAdditional(output);
		output.putInt("water", this.water);
		output.store("quality", WaterQuality.CODEC, this.quality);
		output.store("ingredients", ItemStack.CODEC.listOf(), this.ingredients);
		output.putInt("progress", this.progress);
		output.store("stew", ItemStack.OPTIONAL_CODEC, this.stew);
		output.putInt("salt", this.salt);
		output.store("dyes", ItemStack.CODEC.listOf(), this.dyes);
	}

	@Override
	protected void loadAdditional(final ValueInput input) {
		super.loadAdditional(input);
		this.water = input.getIntOr("water", 0);
		this.quality = input.read("quality", WaterQuality.CODEC).orElse(WaterQuality.CLEAN);
		this.ingredients.clear();
		input.read("ingredients", ItemStack.CODEC.listOf()).ifPresent(this.ingredients::addAll);
		this.progress = input.getIntOr("progress", 0);
		this.stew = input.read("stew", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
		this.salt = input.getIntOr("salt", 0);
		this.dyes.clear();
		input.read("dyes", ItemStack.CODEC.listOf()).ifPresent(this.dyes::addAll);
	}
}
