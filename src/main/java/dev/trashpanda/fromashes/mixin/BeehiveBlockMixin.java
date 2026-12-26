package dev.trashpanda.fromashes.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.trashpanda.fromashes.core.CuttingTools;
import dev.trashpanda.fromashes.harvest.Harvesting;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Honeycomb is cut out with anything sharp, and honey goes into a bowl as well as into a bottle. The bees think the same of it as before. */
@Mixin(BeehiveBlock.class)
public abstract class BeehiveBlockMixin extends BaseEntityBlock {
	/** A wild nest is round. A hive that somebody built is a box. */
	@Unique
	private static final VoxelShape NEST = Block.column(12.0, 1.0, 16.0);

	private BeehiveBlockMixin(final Properties properties) {
		super(properties);
	}

	@Override
	protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
		return state.is(Blocks.BEE_NEST) ? NEST : super.getShape(state, level, pos, context);
	}

	/** The first question is whether it is a pair of shears, the second whether it is a bottle. */
	@ModifyExpressionValue(method = "useItemOn", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;is(Ljava/lang/Object;)Z", ordinal = 0))
	private boolean fromAshes$cutsComb(final boolean shears, @Local(argsOnly = true) final ItemStack tool) {
		return shears || tool.is(CuttingTools.TAG);
	}

	@ModifyExpressionValue(method = "useItemOn", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;is(Ljava/lang/Object;)Z", ordinal = 1))
	private boolean fromAshes$holdsHoney(final boolean bottle, @Local(argsOnly = true) final ItemStack container) {
		return bottle || container.is(Items.BOWL);
	}

	/** Asked after the container was used up, so the stack may be empty by now. */
	@ModifyExpressionValue(method = "useItemOn", at = @At(value = "FIELD", target = "Lnet/minecraft/world/item/Items;HONEY_BOTTLE:Lnet/minecraft/world/item/Item;"))
	private Item fromAshes$honey(final Item bottle, @Local final Item container) {
		return container == Items.BOWL ? Harvesting.HONEY_BOWL : bottle;
	}

	@WrapOperation(method = "useItemOn", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/world/item/ItemStack;hurtAndBreak(ILnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;)V"))
	private void fromAshes$wear(final ItemStack tool, final int amount, final LivingEntity user, final EquipmentSlot slot, final Operation<Void> original) {
		if (tool.is(CuttingTools.TAG) && user instanceof Player player) {
			CuttingTools.wear(tool, player);
		} else {
			original.call(tool, amount, user, slot);
		}
	}
}
