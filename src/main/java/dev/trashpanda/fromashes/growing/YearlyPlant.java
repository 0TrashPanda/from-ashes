package dev.trashpanda.fromashes.growing;

import dev.trashpanda.fromashes.climate.ClimateMath;
import dev.trashpanda.fromashes.climate.Seasons;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.core.CuttingTools;
import dev.trashpanda.fromashes.core.HandPicked;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

import java.util.List;

/** A block that follows a {@link Rhythm}. What it gives when it is picked is in its loot table, by stage. */
public interface YearlyPlant {
	EnumProperty<Stage> STAGE = EnumProperty.create("stage", Stage.class);

	Rhythm rhythm();

	/** False for a plant, or a part of one, that never gets further than resting. */
	default boolean bears(final BlockState state, final BlockPos pos) {
		return true;
	}

	/** How it should look at a moment. */
	default BlockState turned(final BlockState state, final Level level, final long clock, final BlockPos pos) {
		if (!this.bears(state, pos)) {
			return state.setValue(STAGE, Stage.RESTING);
		}

		return state.setValue(STAGE, this.rhythm().after(state.getValue(STAGE), Seasons.at(level, clock).inYear(), yearAverage(pos)));
	}

	/** What a year is like at a place, from its first day to its last. */
	static float yearAverage(final BlockPos pos) {
		return ClimateMath.yearAverage(ClimateMath.latitude(pos.getZ(), AshesConfig.get().blocksFromHotToCold), pos.getY());
	}

	/** Why there is nothing to take. */
	private String refusal(final Stage stage, final BlockPos pos) {
		float average = yearAverage(pos);
		return stage.isPickable() ? "needs_knife" : average < this.rhythm().coldest() ? "too_cold" : average > this.rhythm().hottest() ? "too_hot" : stage.getSerializedName();
	}

	/** Whether it can go from what it is to what the date says. */
	default boolean mayTurn(final Stage now, final Stage date) {
		return true;
	}

	/** For a random tick. */
	default void turn(final BlockState state, final ServerLevel level, final BlockPos pos) {
		BlockState now = this.turned(state, level, Growing.clock(level), pos);
		if (now != state && this.mayTurn(state.getValue(STAGE), now.getValue(STAGE))) {
			level.setBlock(pos, now, Block.UPDATE_CLIENTS);
		}
	}

	/** Takes what is there and leaves the plant. */
	default InteractionResult pick(final BlockState state, final Level level, final BlockPos pos, final Player player, final BlockHitResult hit) {
		ItemStack held = player.getMainHandItem();
		if (!held.isEmpty() && !held.is(CuttingTools.TAG)) {
			return InteractionResult.PASS;
		}

		if (level instanceof ServerLevel server) {
			Stage stage = state.getValue(STAGE);
			List<ItemStack> harvest = stage.isPickable() ? Block.getDrops(state, server, pos, null, player, held) : List.of();
			if (harvest.isEmpty()) {
				player.sendOverlayMessage(Component.translatable("message.from-ashes.yearly." + this.refusal(stage, pos)));
				return InteractionResult.SUCCESS;
			}

			harvest.forEach(stack -> HandPicked.drop(server, pos, stack, player, hit.getLocation()));
			server.setBlock(pos, state.setValue(STAGE, Stage.PICKED), Block.UPDATE_CLIENTS);
			server.playSound(null, pos, SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, SoundSource.BLOCKS, 0.8F, 0.9F + 0.2F * server.getRandom().nextFloat());
			if (!held.isEmpty()) {
				CuttingTools.wear(held, player);
			}
		}

		return InteractionResult.SUCCESS;
	}
}
