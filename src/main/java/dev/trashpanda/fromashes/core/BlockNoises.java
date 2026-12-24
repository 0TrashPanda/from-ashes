package dev.trashpanda.fromashes.core;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;

/** Borrows the sound of a known block for something that is made of the same stuff. */
public final class BlockNoises {
	private BlockNoises() {
	}

	public static void place(final ServerLevel level, final BlockPos pos, final Block like, final float volume, final float pitch) {
		like.defaultBlockState().getSounds(level).placeSound().ifPresent(sound -> level.playSound(null, pos, sound.value(), SoundSource.BLOCKS, volume, pitch));
	}
}
