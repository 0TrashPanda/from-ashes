package dev.trashpanda.fromashes.plants;

import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/** A tree grows from its fruit: use a nut on the ground, or sneak and use what you could also eat. */
public final class Planting {
	private static final Map<Item, Block> TREES = new HashMap<>();

	private Planting() {
	}

	static void initialize() {
		UseBlockCallback.EVENT.register(Planting::plant);
	}

	static void grows(final Item fruit, final Block sapling) {
		TREES.put(fruit, sapling);
	}

	/** Null for what is no seed. */
	public static @Nullable Block sapling(final ItemStack fruit) {
		return TREES.get(fruit.getItem());
	}

	private static InteractionResult plant(final Player player, final Level level, final InteractionHand hand, final BlockHitResult hit) {
		ItemStack held = player.getItemInHand(hand);
		Block sapling = sapling(held);
		if (sapling == null || player.isSpectator() || held.has(DataComponents.FOOD) && !player.isSecondaryUseActive()) {
			return InteractionResult.PASS;
		}

		boolean covered = level.getBlockState(hit.getBlockPos()).canBeReplaced();
		BlockPos pos = covered ? hit.getBlockPos() : hit.getBlockPos().relative(hit.getDirection());
		BlockState planted = sapling.defaultBlockState();
		if (!covered && hit.getDirection() != Direction.UP || !level.getBlockState(pos).canBeReplaced() || !level.getFluidState(pos).isEmpty()
			|| !planted.canSurvive(level, pos) || !level.mayInteract(player, pos) || !player.mayUseItemAt(pos, hit.getDirection(), held)) {
			return InteractionResult.PASS;
		}

		if (level instanceof ServerLevel server) {
			server.setBlockAndUpdate(pos, planted);
			sapling.setPlacedBy(server, pos, planted, player, held);
			server.playSound(null, pos, SoundEvents.CROP_PLANTED, SoundSource.BLOCKS, 1.0F, 1.0F);
			held.consume(1, player);
		}

		return InteractionResult.SUCCESS;
	}
}
