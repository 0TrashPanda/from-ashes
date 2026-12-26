package dev.trashpanda.fromashes.regrowth;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.trashpanda.fromashes.trunks.LivingWood;
import dev.trashpanda.fromashes.trunks.LyingTrunkBlock;
import dev.trashpanda.fromashes.trunks.Trunks;
import dev.trashpanda.fromashes.youngtrees.YoungTree;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;

/** A tree that a storm broke: its stump, and its trunk on the ground beside it, thinner to the top. */
record FallenTree(YoungTree kind) implements Feature {
	static final MapCodec<FallenTree> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
		StringRepresentable.fromEnum(YoungTree::values).fieldOf("kind").forGetter(FallenTree::kind)
	).apply(instance, FallenTree::new));

	private static final int SHORTEST = 3;
	private static final int LONGEST = 7;
	private static final int THICKEST = 4;
	private static final float MUSHROOMS = 0.12F;

	@Override
	public MapCodec<FallenTree> codec() {
		return CODEC;
	}

	@Override
	public boolean place(final WorldGenLevel level, final ChunkGenerator generator, final RandomSource random, final BlockPos pos) {
		if (!isFree(level, pos)) {
			return false;
		}

		Direction falls = Direction.Plane.HORIZONTAL.getRandomDirection(random);
		BlockPos.MutableBlockPos at = pos.mutable().move(falls, 1 + random.nextInt(2));
		BlockPos foot = at.immutable();
		int wanted = SHORTEST + random.nextInt(LONGEST - SHORTEST + 1);
		int length = 0;
		while (length < wanted && isFree(level, at)) {
			length++;
			at.move(falls);
		}

		if (length < SHORTEST) {
			return false;
		}

		level.setBlock(pos, Regrowth.STUMP.defaultBlockState().setValue(StumpBlock.KIND, this.kind).setValue(StumpBlock.SIZE, StumpBlock.Size.THICK), Block.UPDATE_CLIENTS);
		BlockState trunk = Trunks.LYING.defaultBlockState().setValue(LivingWood.KIND, this.kind).setValue(LyingTrunkBlock.AXIS, falls.getAxis());
		for (int i = 0; i < length; i++) {
			BlockPos lies = foot.relative(falls, i);
			level.setBlock(lies, trunk.setValue(LyingTrunkBlock.WIDTH, THICKEST - i * 3 / length), Block.UPDATE_CLIENTS);
			BlockPos beside = lies.relative(random.nextBoolean() ? falls.getClockWise() : falls.getCounterClockWise());
			if (random.nextFloat() < MUSHROOMS && isFree(level, beside)) {
				BlockState mushroom = (random.nextInt(3) == 0 ? Blocks.RED_MUSHROOM : Blocks.BROWN_MUSHROOM).defaultBlockState();
				if (mushroom.canSurvive(level, beside)) {
					level.setBlock(beside, mushroom, Block.UPDATE_CLIENTS);
				}
			}
		}

		return true;
	}

	private static boolean isFree(final WorldGenLevel level, final BlockPos pos) {
		BlockState there = level.getBlockState(pos);
		return there.canBeReplaced() && there.getFluidState().isEmpty() && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
	}
}
