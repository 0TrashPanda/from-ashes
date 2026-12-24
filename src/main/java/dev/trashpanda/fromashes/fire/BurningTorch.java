package dev.trashpanda.fromashes.fire;

import dev.trashpanda.fromashes.core.AshesConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** What the standing and the wall torch share. Age 15 and unlit is burnt out. */
final class BurningTorch {
	static final BooleanProperty LIT = BlockStateProperties.LIT;
	static final IntegerProperty AGE = BlockStateProperties.AGE_15;
	/** Longer than a night, shorter than a trip underground that you did not prepare for. */
	static final int LIFE_SECONDS = 832;
	private static final int STAGES = 16;
	private static final int STAGE_SECONDS = LIFE_SECONDS / STAGES;
	private static final int LAST = STAGES - 1;
	/** An extinguished torch is only worth relighting when most of it is left. */
	private static final int STILL_GOOD = 4;

	private BurningTorch() {
	}

	static int light(final BlockState state) {
		return !state.getValue(LIT) ? 0 : state.getValue(AGE) >= LAST - 1 ? 10 : 14;
	}

	static boolean canLight(final BlockState state) {
		return state.getBlock() instanceof AshesTorch && !state.getValue(LIT) && state.getValue(AGE) < LAST;
	}

	static BlockState lit(final BlockState state, final ItemStack torch) {
		return state.setValue(LIT, true).setValue(AGE, Math.clamp(torch.getDamageValue() / STAGE_SECONDS, 0, LAST));
	}

	static void schedule(final Level level, final BlockPos pos, final BlockState state) {
		if (state.getValue(LIT)) {
			level.scheduleTick(pos, state.getBlock(), STAGE_SECONDS * 20);
		}
	}

	static void burnDown(final BlockState state, final ServerLevel level, final BlockPos pos) {
		if (!state.getValue(LIT) || !AshesConfig.get().firesBurnOut) {
			return;
		}

		int age = state.getValue(AGE);
		if (age < LAST) {
			level.setBlock(pos, state.setValue(AGE, age + 1), Block.UPDATE_ALL);
			schedule(level, pos, state);
		} else {
			putOut(state, level, pos);
		}
	}

	static void putOut(final BlockState state, final ServerLevel level, final BlockPos pos) {
		level.setBlock(pos, state.setValue(LIT, false), Block.UPDATE_ALL);
		level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.2F, 1.6F);
	}

	/** A burning torch keeps burning in your hand; it does not become new again. */
	static ItemStack drop(final BlockState state) {
		int age = state.getValue(AGE);
		if (state.getValue(LIT)) {
			ItemStack torch = new ItemStack(Fires.LIT_TORCH);
			torch.setDamageValue(age * STAGE_SECONDS + (age == 0 ? 0 : STAGE_SECONDS / 2));
			return torch;
		}

		return unlit(age);
	}

	static ItemStack extinguished(final ItemStack litTorch) {
		return unlit(litTorch.getDamageValue() / STAGE_SECONDS);
	}

	private static ItemStack unlit(final int age) {
		return new ItemStack(age < STILL_GOOD ? Fires.TORCH : Items.STICK);
	}
}
