package dev.trashpanda.fromashes.wildlife;

import dev.trashpanda.fromashes.climate.Season;
import dev.trashpanda.fromashes.climate.Seasons;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** Walks from bush to tree to pond and eats leaves, twigs and water plants. In winter it gnaws bark. Nothing is eaten up. */
final class BrowseGoal extends Goal {
	private static final int LOOK = 60;
	private static final int FAR = 11;
	private static final int HIGH = 3;
	private static final int TRIES = 60;
	private static final int PATIENCE = 400;
	/** Ways it tries before it leaves a meal that it cannot get to. */
	private static final int WAYS = 3;
	private static final int SHORT = 120;
	private static final int LONGER = 240;
	private static final int BITE = 14;
	private static final double REACH = 2.7;
	private static final int TALLEST = 16;

	private final WildAnimal animal;
	private @Nullable BlockPos meal;
	private int nextLook;
	private int began;
	private int until;
	private int ways;

	BrowseGoal(final WildAnimal animal) {
		this.animal = animal;
		this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	/** Looks at a few places only, so a meal in a thick wood is found sooner than one in the open. */
	@Override
	public boolean canUse() {
		if (this.animal.tickCount < this.nextLook) {
			return false;
		}

		RandomSource random = this.animal.getRandom();
		this.nextLook = this.animal.tickCount + LOOK + random.nextInt(LOOK);
		boolean winter = Seasons.now(this.animal.level()).season() == Season.WINTER;
		BlockPos feet = this.animal.blockPosition();
		for (int each = 0; each < TRIES; each++) {
			BlockPos pos = feet.offset(random.nextInt(2 * FAR + 1) - FAR, random.nextInt(HIGH + 2) - 1, random.nextInt(2 * FAR + 1) - FAR);
			if (this.isFood(pos, winter)) {
				this.meal = pos;
				return true;
			}
		}

		return false;
	}

	private boolean isFood(final BlockPos pos, final boolean winter) {
		BlockState state = this.animal.level().getBlockState(pos);
		return state.is(this.animal.kind().browse()) && !isPlanted(state) || winter && state.is(BlockTags.LOGS) && this.isTree(pos);
	}

	private static boolean isPlanted(final BlockState leaves) {
		return leaves.getBlock() instanceof LeavesBlock && leaves.getValue(LeavesBlock.PERSISTENT);
	}

	/** Not the wall of a house. */
	private boolean isTree(final BlockPos log) {
		for (int up = 1; up < TALLEST; up++) {
			BlockState state = this.animal.level().getBlockState(log.above(up));
			if (!state.is(BlockTags.LOGS)) {
				return state.is(BlockTags.LEAVES) && !isPlanted(state);
			}
		}

		return false;
	}

	@Override
	public boolean canContinueToUse() {
		return this.meal != null && (this.until == 0 ? this.animal.tickCount - this.began < PATIENCE : this.animal.tickCount < this.until)
			&& !this.animal.level().getBlockState(this.meal).isAir();
	}

	@Override
	public void start() {
		this.began = this.animal.tickCount;
		this.until = 0;
		this.ways = 0;
	}

	@Override
	public void tick() {
		this.animal.getLookControl().setLookAt(this.meal.getX() + 0.5, this.meal.getY() + 0.5, this.meal.getZ() + 0.5);
		double x = this.meal.getX() + 0.5 - this.animal.getX();
		double z = this.meal.getZ() + 0.5 - this.animal.getZ();
		if (this.until == 0) {
			if (x * x + z * z > REACH * REACH) {
				if (this.animal.getNavigation().isDone()) {
					if (this.ways++ >= WAYS) {
						this.began = this.animal.tickCount - PATIENCE;
						return;
					}

					this.animal.getNavigation().moveTo(this.meal.getX() + 0.5, this.animal.getY(), this.meal.getZ() + 0.5, 1, 0.9);
				}

				return;
			}

			this.until = this.animal.tickCount + SHORT + this.animal.getRandom().nextInt(LONGER);
			this.animal.getNavigation().stop();
			if (this.meal.getY() + 0.5 < this.animal.getY() + 0.5 * this.animal.getBbHeight()) {
				this.animal.setPosture(Posture.GRAZE);
			}
		}

		if (this.animal.getRandom().nextInt(this.adjustedTickDelay(BITE)) == 0 && this.animal.level() instanceof ServerLevel level) {
			BlockState state = level.getBlockState(this.meal);
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), this.meal.getX() + 0.5 - 0.5 * Math.signum(x), this.meal.getY() + 0.5,
				this.meal.getZ() + 0.5 - 0.5 * Math.signum(z), 5, 0.15, 0.15, 0.15, 0.03);
			level.playSound(null, this.meal, SoundEvents.GENERIC_EAT.value(), SoundSource.NEUTRAL, 0.35F, 0.6F);
		}
	}

	@Override
	public void stop() {
		this.meal = null;
		this.animal.getNavigation().stop();
		this.animal.leave(Posture.GRAZE);
	}
}
