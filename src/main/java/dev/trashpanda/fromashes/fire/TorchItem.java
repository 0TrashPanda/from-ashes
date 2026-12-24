package dev.trashpanda.fromashes.fire;

import dev.trashpanda.fromashes.core.AshesConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.StandingAndWallBlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.jspecify.annotations.Nullable;

/** Both the new torch and the burning one. The damage of a burning torch is the seconds it has burnt. */
public final class TorchItem extends StandingAndWallBlockItem {
	private static final int RAIN_BURNS = 3;
	private final boolean lit;

	public TorchItem(final Block standing, final Block wall, final boolean lit, final Properties properties) {
		super(standing, wall, Direction.DOWN, properties);
		this.lit = lit;
	}

	@Override
	protected @Nullable BlockState getPlacementState(final BlockPlaceContext context) {
		BlockState state = super.getPlacementState(context);
		return state != null && this.lit ? BurningTorch.lit(state, context.getItemInHand()) : state;
	}

	@Override
	public InteractionResult useOn(final UseOnContext context) {
		Player player = context.getPlayer();
		if (player != null && this.pointsAtLava(context.getLevel(), player)) {
			return this.use(context.getLevel(), player, context.getHand());
		}

		return super.useOn(context);
	}

	@Override
	public InteractionResult use(final Level level, final Player player, final InteractionHand hand) {
		if (this.lit || !this.pointsAtLava(level, player)) {
			return InteractionResult.PASS;
		}

		return Fires.lightHeldTorch(level, player, hand);
	}

	private boolean pointsAtLava(final Level level, final Player player) {
		BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
		return !this.lit && hit.getType() == HitResult.Type.BLOCK && level.getFluidState(hit.getBlockPos()).is(FluidTags.LAVA);
	}

	@Override
	public void inventoryTick(final ItemStack stack, final ServerLevel level, final Entity owner, final @Nullable EquipmentSlot slot) {
		if (!this.lit || !(owner instanceof Player player) || player.isCreative() || (level.getGameTime() + owner.getId()) % 20 != 0) {
			return;
		}

		BlockPos head = BlockPos.containing(player.getEyePosition());
		boolean drowned = player.isUnderWater();
		if (!drowned && !AshesConfig.get().firesBurnOut) {
			return;
		}

		int burnt = stack.getDamageValue() + (level.isRainingAt(head) ? RAIN_BURNS : 1);
		if (drowned || burnt >= stack.getMaxDamage()) {
			replace(player, stack, BurningTorch.extinguished(stack));
			level.playSound(null, player.getX(), player.getEyeY(), player.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.3F, 1.5F);
			player.sendOverlayMessage(Campfires.message(drowned ? "torch_drowned" : "torch_burnt_out"));
		} else {
			stack.setDamageValue(burnt);
		}
	}

	private static void replace(final Player player, final ItemStack old, final ItemStack replacement) {
		for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
			if (player.getInventory().getItem(slot) == old) {
				player.getInventory().setItem(slot, replacement);
				return;
			}
		}
	}
}
