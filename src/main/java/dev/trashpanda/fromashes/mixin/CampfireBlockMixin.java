package dev.trashpanda.fromashes.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.trashpanda.fromashes.core.FireStates;
import dev.trashpanda.fromashes.fire.Campfires;
import dev.trashpanda.fromashes.fire.Look;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.ToIntFunction;

/** A campfire is as large as what lies in it. Placing one does not light it. */
@Mixin(CampfireBlock.class)
public abstract class CampfireBlockMixin extends BaseEntityBlock {
	protected CampfireBlockMixin(final Properties properties) {
		super(properties);
	}

	@Inject(method = "createBlockStateDefinition", at = @At("TAIL"))
	private void fromAshes$sizes(final StateDefinition.Builder<Block, BlockState> builder, final CallbackInfo info) {
		builder.add(FireStates.SIZE, FireStates.EMBERS, FireStates.CLEAN);
		// The states are made right after this, and each asks how bright it is.
		BlockBehaviour.Properties properties = this.properties();
		ToIntFunction<BlockState> full = ((BlockPropertiesAccessor) properties).fromAshes$light();
		properties.lightLevel(state -> FireStates.light(state, full.applyAsInt(state)));
	}

	@Inject(method = "<init>", at = @At("TAIL"))
	private void fromAshes$full(final CallbackInfo info) {
		this.registerDefaultState(this.defaultBlockState().setValue(FireStates.SIZE, FireStates.FULL).setValue(FireStates.EMBERS, false).setValue(FireStates.CLEAN, false));
	}

	@ModifyReturnValue(method = "getStateForPlacement", at = @At("RETURN"))
	private @Nullable BlockState fromAshes$unlit(final @Nullable BlockState state) {
		return state == null ? null : state.setValue(CampfireBlock.LIT, false);
	}

	@Inject(method = "getShape", at = @At("HEAD"), cancellable = true)
	private void fromAshes$asHighAsItIs(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context, final CallbackInfoReturnable<VoxelShape> info) {
		Look look = Campfires.look(level.getBlockEntity(pos));
		if (look != null) {
			info.setReturnValue(Campfires.shape(look));
		}
	}

	/** You step over tinder and a few sticks. */
	@Override
	protected VoxelShape getCollisionShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
		Look look = Campfires.look(level.getBlockEntity(pos));
		return look != null && !look.isObstacle() ? Shapes.empty() : super.getCollisionShape(state, level, pos, context);
	}

	/** What only lies there is picked up at once. */
	@Override
	protected float getDestroyProgress(final BlockState state, final Player player, final BlockGetter level, final BlockPos pos) {
		float progress = super.getDestroyProgress(state, player, level, pos);
		Look look = Campfires.look(level.getBlockEntity(pos));
		return look == null ? progress : look.isObstacle() ? progress * 4.0F : 1.0F;
	}
}
