package dev.trashpanda.fromashes.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.trashpanda.fromashes.core.FireStates;
import dev.trashpanda.fromashes.fire.Campfires;
import dev.trashpanda.fromashes.fire.Look;
import net.fabricmc.fabric.api.blockgetter.v2.RenderDataBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CampfireCookingRecipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Campfires use up what lies in them, their embers cool, and players see what is left. */
@Mixin(CampfireBlockEntity.class)
public abstract class CampfireBlockEntityMixin extends BlockEntity implements Look.Holder, RenderDataBlockEntity {
	@Unique
	private static final String LOOK = "from_ashes_look";

	@Unique
	private @Nullable Look look;

	private CampfireBlockEntityMixin(final BlockEntityType<?> type, final BlockPos pos, final BlockState state) {
		super(type, pos, state);
	}

	@Shadow
	public abstract NonNullList<ItemStack> getItems();

	@Inject(method = "cookTick", at = @At("HEAD"), cancellable = true)
	private static void fromAshes$burn(final ServerLevel level, final BlockPos pos, final BlockState state, final CampfireBlockEntity entity,
		final RecipeManager.CachedCheck<SingleRecipeInput, CampfireCookingRecipe> recipes, final CallbackInfo info) {
		if (!Campfires.tick(level, pos, state, entity)) {
			info.cancel();
		}
	}

	@Inject(method = "cooldownTick", at = @At("HEAD"), cancellable = true)
	private static void fromAshes$coolDown(final Level level, final BlockPos pos, final BlockState state, final CampfireBlockEntity entity, final CallbackInfo info) {
		if (level instanceof ServerLevel server) {
			Campfires.tick(server, pos, state, entity);
			if (entity.isRemoved()) {
				info.cancel();
			}
		}
	}

	/** A small fire hardly smokes, charcoal even less, and a damp one smokes a lot. */
	@Inject(method = "particleTick", at = @At("HEAD"), cancellable = true)
	private static void fromAshes$smoke(final Level level, final BlockPos pos, final BlockState state, final CampfireBlockEntity entity, final CallbackInfo info) {
		RandomSource random = level.getRandom();
		Look look = Campfires.look(entity);
		if (look != null && look.damp()) {
			level.addParticle(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.3 + 0.4 * random.nextDouble(), pos.getY() + 0.4, pos.getZ() + 0.3 + 0.4 * random.nextDouble(), 0.0, 0.05, 0.0);
		} else if (FireStates.burnsClean(state) ? random.nextInt(FireStates.CLEAN_SMOKES_LESS) != 0 : random.nextInt(FireStates.FULL) >= state.getValue(FireStates.SIZE)) {
			info.cancel();
		}
	}

	@Inject(method = "preRemoveSideEffects", at = @At("HEAD"))
	private void fromAshes$fallApart(final BlockPos pos, final BlockState state, final CallbackInfo info) {
		if (this.level != null) {
			Campfires.contents((CampfireBlockEntity) (Object) this).forEach(stack -> Block.popResource(this.level, pos, stack));
		}
	}

	@ModifyReturnValue(method = "getUpdateTag", at = @At("RETURN"))
	private CompoundTag fromAshes$tellPlayers(final CompoundTag tag) {
		Look now = Campfires.look(this);
		if (now != null) {
			Look.CODEC.encodeStart(NbtOps.INSTANCE, now).ifSuccess(value -> tag.put(LOOK, value));
		}

		return tag;
	}

	@Inject(method = "loadAdditional", at = @At("TAIL"))
	private void fromAshes$see(final ValueInput input, final CallbackInfo info) {
		input.read(LOOK, Look.CODEC).ifPresent(now -> this.look = now);
		if (this.level != null && this.level.isClientSide()) {
			// It is part of the terrain, which is only drawn again when somebody asks for it.
			this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_ALL_IMMEDIATE);
		}
	}

	@Override
	public @Nullable Look fromAshes$look() {
		return this.look;
	}

	@Override
	public void fromAshes$look(final @Nullable Look look) {
		this.look = look;
	}

	@Override
	public @Nullable Object getRenderData() {
		int food = 0;
		for (int slot = 0; slot < this.getItems().size(); slot++) {
			food |= this.getItems().get(slot).isEmpty() ? 0 : 1 << slot;
		}

		return this.look == null ? null : new Look.Shown(this.look, food);
	}
}
