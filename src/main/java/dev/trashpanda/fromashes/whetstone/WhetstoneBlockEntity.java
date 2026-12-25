package dev.trashpanda.fromashes.whetstone;

import dev.trashpanda.fromashes.core.Rough;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Holds the workpiece and how far along it is, so you can stop and come back. */
public class WhetstoneBlockEntity extends BlockEntity {
	/** Ticks one stroke takes. Clicking faster does not help. */
	public static final int TICKS_PER_STROKE = 10;
	private static final float EXHAUSTION = 0.05F;

	private ItemStack workpiece = ItemStack.EMPTY;
	private String recipe = "";
	private int strokes;
	private long nextStroke;
	private long wetUntil;

	public WhetstoneBlockEntity(final BlockPos pos, final BlockState state) {
		super(Whetstones.BLOCK_ENTITY, pos, state);
	}

	long wetUntil() {
		return this.wetUntil;
	}

	void stayWetUntil(final long gameTime) {
		this.wetUntil = gameTime;
		this.setChanged();
	}

	public boolean isWorking() {
		return !this.workpiece.isEmpty();
	}

	public ItemStack workpiece() {
		return this.workpiece;
	}

	/** Takes one item from the player's main hand and lays it on the stone. */
	void start(final ServerPlayer player, final RecipeHolder<WhetstoneShapingRecipe> chosen) {
		this.workpiece = player.getMainHandItem().consumeAndReturn(1, player);
		this.recipe = chosen.id().identifier().toString();
		this.strokes = 0;
		this.setChanged();
		player.sendOverlayMessage(Component.translatable("message.from-ashes.whetstone.start", chosen.value().displayName()));
	}

	/** One pull over the stone. Finishes the piece when enough are done. */
	void stroke(final ServerLevel level, final ServerPlayer player) {
		long now = level.getGameTime();
		if (now < this.nextStroke) {
			return;
		}

		WhetstoneShapingRecipe shape = this.findRecipe(level);
		if (shape == null) {
			// The recipe was removed: give the item back instead of trapping it.
			this.takeBack(player);
			return;
		}

		this.nextStroke = now + TICKS_PER_STROKE;
		this.strokes++;
		player.causeFoodExhaustion(EXHAUSTION);
		BlockPos pos = this.getBlockPos();
		level.playSound(null, pos, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.25F, 1.3F + level.getRandom().nextFloat() * 0.3F);
		level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, ItemStackTemplate.fromNonEmptyStack(this.workpiece)),
			pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 4, 0.15, 0.05, 0.15, 0.02);

		int needed = shape.strokesFor(this.workpiece);
		if (this.strokes >= needed) {
			ItemStack result = shape.assemble(new SingleRecipeInput(this.workpiece));
			this.workpiece = ItemStack.EMPTY;
			player.sendOverlayMessage(Component.translatable("message.from-ashes.whetstone.done", result.getHoverName()));
			give(player, result);
		} else {
			player.sendOverlayMessage(Component.translatable("message.from-ashes.whetstone.progress", shape.displayName(), Rough.progress(this.strokes / (float) needed)));
		}

		this.setChanged();
	}

	/** Gives a metal edge back, a little with every stroke. The tool stays in the hand. */
	void sharpen(final ServerLevel level, final ServerPlayer player, final ItemStack tool) {
		long now = level.getGameTime();
		if (now < this.nextStroke) {
			return;
		}

		this.nextStroke = now + TICKS_PER_STROKE;
		player.causeFoodExhaustion(EXHAUSTION);
		Sharpening.stroke(tool);
		level.playSound(null, this.getBlockPos(), SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.25F, 1.6F + level.getRandom().nextFloat() * 0.3F);
		player.sendOverlayMessage(Component.translatable(Sharpening.isWorn(tool) ? "message.from-ashes.whetstone.sharpening" : "message.from-ashes.whetstone.sharp",
			Rough.progress(1.0F - tool.getDamageValue() / (float) tool.getMaxDamage())));
	}

	void takeBack(final ServerPlayer player) {
		ItemStack stack = this.workpiece;
		this.workpiece = ItemStack.EMPTY;
		this.setChanged();
		give(player, stack);
	}

	private static void give(final Player player, final ItemStack stack) {
		player.getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY);
	}

	private WhetstoneShapingRecipe findRecipe(final ServerLevel level) {
		Identifier id = Identifier.tryParse(this.recipe);
		return id == null ? null : level.recipeAccess().byKey(ResourceKey.create(Registries.RECIPE, id))
			.map(RecipeHolder::value)
			.filter(WhetstoneShapingRecipe.class::isInstance)
			.map(WhetstoneShapingRecipe.class::cast)
			.orElse(null);
	}

	@Override
	public void preRemoveSideEffects(final BlockPos pos, final BlockState state) {
		if (this.level != null && this.isWorking()) {
			Block.popResource(this.level, pos, this.workpiece);
			this.workpiece = ItemStack.EMPTY;
		}
	}

	@Override
	protected void saveAdditional(final ValueOutput output) {
		super.saveAdditional(output);
		output.store("workpiece", ItemStack.OPTIONAL_CODEC, this.workpiece);
		output.putString("recipe", this.recipe);
		output.putInt("strokes", this.strokes);
		output.putLong("wet_until", this.wetUntil);
	}

	@Override
	protected void loadAdditional(final ValueInput input) {
		super.loadAdditional(input);
		this.workpiece = input.read("workpiece", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
		this.recipe = input.getStringOr("recipe", "");
		this.strokes = input.getIntOr("strokes", 0);
		this.wetUntil = input.getLongOr("wet_until", 0L);
	}
}
