package dev.trashpanda.fromashes.wildlife;

import dev.trashpanda.fromashes.climate.Climate;
import dev.trashpanda.fromashes.climate.Season;
import dev.trashpanda.fromashes.climate.SeasonTime;
import dev.trashpanda.fromashes.climate.Seasons;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** Flies off when it is startled, breeds in a nest, and may leave the land in winter. The young do all of it on foot. */
public class WildBird extends WildAnimal {
	private static final double FLOCK = 24.0;
	/** Checks of the surroundings, one every {@link #ROUND} ticks, until a bird leads the others somewhere else for no reason. */
	private static final int RESTLESS = 150;
	private static final int ROUND = 100;
	private static final int REACTS = 7;
	/** After landing it does not fly again for this many ticks, as long as nobody is near. */
	private static final int RESTS = 120;
	private static final double TOO_NEAR = 24.0;
	private static final int TRIES = 14;
	private static final int SPREAD = 8;
	private static final int NEST_TRIES = 24;
	private static final int NEST_FAR = 5;
	private static final int BREEDS_WITHIN = 10;
	/** Blocks around it in which nobody may see it vanish. */
	private static final double UNSEEN = 112.0;
	/** Pixels of water that carry it. Its belly stays under. */
	private static final VoxelShape WATERLINE = Block.column(16.0, 0.0, 10.5);
	private static final double SLOW_FALL = 0.6;

	/** Average of a day, in degrees, below which there is nothing left to eat. */
	private static final float TOO_COLD = 6.0F;
	private static final float LEAVES_FROM = 0.45F;
	private static final float LEAVES_UNTIL = 0.35F;
	private static final float BACK_AT = 0.12F;

	private @Nullable Flight flight;
	private long landed = -1_000L;
	private @Nullable BlockPos nest;
	/** Put here by somebody, so it does not follow the seasons. */
	private boolean settled;

	/**
	 * @param to     where it lands, or for those that leave the land, where they started
	 * @param way    of the flock
	 * @param slot   its place in the flock, 0 for the first one
	 * @param starts game time
	 * @param leaves for the winter
	 */
	record Flight(Vec3 to, Vec3 way, int slot, long starts, boolean leaves) {
		private static final double ASIDE = 2.6;
		private static final double BEHIND = 2.2;

		/** Its place in the wedge after this many blocks. */
		Vec3 inFormation(final double blocks) {
			int row = (this.slot + 1) / 2;
			double side = (this.slot % 2 == 0 ? 1.0 : -1.0) * row * ASIDE;
			return this.to.add(this.way.scale(blocks - row * BEHIND)).add(-this.way.z * side, 0.0, this.way.x * side);
		}
	}

	public WildBird(final EntityType<? extends WildAnimal> type, final Level level) {
		super(type, level);
		if (this.swims()) {
			this.setPathfindingMalus(PathType.WATER, 0.0F);
			this.setPathfindingMalus(PathType.WATER_BORDER, 0.0F);
		}
	}

	@Override
	protected void registerGoals() {
		super.registerGoals();
		this.goalSelector.addGoal(-1, new FlyGoal(this));
		this.goalSelector.addGoal(4, new BroodGoal(this));
		if (this.swims()) {
			this.goalSelector.addGoal(6, new PaddleGoal(this));
		}
	}

	final boolean swims() {
		return this.kind().has(Habit.SWIMS);
	}

	// ---- flying

	@Nullable Flight flight() {
		return this.flight;
	}

	public boolean isFlying() {
		return this.posture() == Posture.FLY;
	}

	public boolean canFly() {
		return this.isAlive() && !this.isBaby() && this.flight == null && !this.isLeashed() && !this.isPassenger() && !this.isStuck();
	}

	/** Away from somebody. The whole flock is told the same way, and lands together. */
	@Override
	public boolean escapes(final Player from, final Vec3 way) {
		if (this.flight != null) {
			return true;
		}

		if (!this.canFly()) {
			return false;
		}

		boolean rests = this.level().getGameTime() - this.landed < RESTS && this.distanceToSqr(from) > TOO_NEAR * TOO_NEAR;
		return rests || this.takeOff(way);
	}

	/** Public for the tests and pictures. */
	public boolean takeOff(final Vec3 way) {
		if (!(this.level() instanceof ServerLevel level) || !this.canFly()) {
			return false;
		}

		// The same for all that got the same way.
		double luck = Math.abs(way.x * 977.0 + way.z * 331.0) % 1.0;
		double far = this.kind().wings().far() * (0.7 + 0.6 * luck);
		Vec3 to = null;
		for (double share = 1.0; share > 0.2 && to == null; share -= 0.25) {
			to = this.landingNear(level, this.position().add(way.scale(share * far)));
		}

		if (to == null) {
			return false;
		}

		this.flight = new Flight(to, way, 0, level.getGameTime() + this.random.nextInt(REACTS), false);
		return true;
	}

	/** To one place, such as its nest. */
	boolean flyTo(final Vec3 to) {
		if (this.canFly()) {
			this.flight = new Flight(to, to.subtract(this.position()).multiply(1.0, 0.0, 1.0).normalize(), 0, this.level().getGameTime(), false);
		}

		return this.flight != null;
	}

	void land() {
		this.flight = null;
		this.landed = this.level().getGameTime();
	}

	/** On open ground, on water or in a treetop, whatever suits it best. Null when that land is not awake. */
	private @Nullable Vec3 landingNear(final ServerLevel level, final Vec3 around) {
		Vec3 best = null;
		int bestScore = 0;
		for (int attempt = 0; attempt < TRIES; attempt++) {
			int spread = this.swims() ? SPREAD * (1 + attempt / 4) : SPREAD;
			int x = (int) Math.floor(around.x) + this.random.nextInt(2 * spread + 1) - spread;
			int z = (int) Math.floor(around.z) + this.random.nextInt(2 * spread + 1) - spread;
			BlockPos column = new BlockPos(x, this.getBlockY(), z);
			if (!isAwake(level, column)) {
				continue;
			}

			BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, column).below();
			BlockState on = level.getBlockState(top);
			int score = this.likes(on);
			if (score > bestScore) {
				bestScore = score;
				best = Vec3.atBottomCenterOf(top).add(0.0, on.getFluidState().isEmpty() ? 1.0 : 0.65, 0.0);
			}
		}

		return best;
	}

	private int likes(final BlockState on) {
		boolean inTrees = this.kind().has(Habit.PERCHES);
		if (on.getFluidState().is(FluidTags.WATER)) {
			return this.swims() ? 4 : 0;
		}

		if (on.is(BlockTags.LEAVES)) {
			return inTrees ? 3 : 1;
		}

		return on.getFluidState().isEmpty() ? inTrees ? 3 : 2 : 0;
	}

	static boolean isAwake(final ServerLevel level, final BlockPos pos) {
		return level.hasChunkAt(pos) && level.isPositionEntityTicking(pos);
	}

	@Override
	public boolean causeFallDamage(final double distance, final float modifier, final DamageSource source) {
		return false;
	}

	@Override
	public void aiStep() {
		super.aiStep();
		Vec3 movement = this.getDeltaMovement();
		if (this.isAlive() && !this.isLoose() && !this.onGround() && !this.isInWater() && movement.y < 0.0) {
			this.setDeltaMovement(movement.multiply(1.0, SLOW_FALL, 1.0));
		}
	}

	// ---- on the water, the way vanilla's strider stands on lava

	@Override
	protected PathNavigation createNavigation(final Level level) {
		return !this.swims() ? super.createNavigation(level) : new GroundPathNavigation(this, level) {
			@Override
			public boolean isStableDestination(final BlockPos pos) {
				return this.level.getFluidState(pos).is(FluidTags.WATER) || super.isStableDestination(pos);
			}
		};
	}

	@Override
	public boolean canStandOnFluid(final FluidState fluid) {
		return this.swims() && this.isAlive() && fluid.is(FluidTags.WATER);
	}

	@Override
	public VoxelShape getLiquidCollisionShape() {
		return this.swims() ? WATERLINE : super.getLiquidCollisionShape();
	}

	@Override
	public void tick() {
		super.tick();
		if (this.swims() && this.isAlive() && !this.isLoose() && this.isInWater()) {
			if (CollisionContext.of(this).isAbove(WATERLINE, this.blockPosition(), true) && !this.level().getFluidState(this.blockPosition().above()).is(FluidTags.WATER)) {
				this.setOnGround(true);
			} else {
				this.setDeltaMovement(this.getDeltaMovement().scale(0.5).add(0.0, 0.1, 0.0));
			}
		}
	}

	// ---- the year

	@Override
	public void liveByCalendar(final ServerLevel level) {
		super.liveByCalendar(level);
		if (this.nest != null && this.isAwakeAt(level, this.nest) && !NestBlock.hasEggs(level.getBlockState(this.nest))) {
			this.nest = null;
			this.clearHome();
		}

		if (this.flight != null || this.isFamiliar() || this.nest != null) {
			return;
		}

		if (this.kind().has(Habit.MIGRATES) && !this.settled && isAway(level, this.blockPosition(), this.late())) {
			this.leaveForWinter(level);
		} else if (!this.kind().has(Habit.SITS_TIGHT) && level.isBrightOutside() && this.random.nextInt(RESTLESS) == 0 && this.onGround()) {
			double angle = this.random.nextDouble() * 2.0 * Math.PI;
			Vec3 way = new Vec3(Math.cos(angle), 0.0, Math.sin(angle));
			this.takeOff(way);
			this.flock().forEach(other -> other.takeOff(way));
		}
	}

	private boolean isAwakeAt(final ServerLevel level, final BlockPos pos) {
		return level.hasChunkAt(pos);
	}

	/** Those around it that go where it goes. */
	private List<WildBird> flock() {
		List<WildBird> flock = new ArrayList<>();
		for (WildAnimal other : this.herd(FLOCK)) {
			if (other instanceof WildBird bird && !bird.isFamiliar() && !bird.settled && bird.nest == null) {
				flock.add(bird);
			}
		}

		return flock;
	}

	/** Whether birds that spend the winter elsewhere are gone now. late: 0 to 1, not all flocks leave on the same day. */
	static boolean isAway(final ServerLevel level, final BlockPos pos, final float late) {
		SeasonTime date = Seasons.now(level);
		boolean time = switch (date.season()) {
			case AUTUMN -> date.progress() > LEAVES_FROM + LEAVES_UNTIL * late;
			case WINTER -> true;
			case SPRING -> date.progress() < BACK_AT;
			case SUMMER -> false;
		};
		return time && Climate.outsideAllDay(level, pos, level.getOverworldClockTime()) < TOO_COLD;
	}

	/** South, high up and in a wedge. What nobody sees goes without the show. */
	private void leaveForWinter(final ServerLevel level) {
		List<WildBird> flock = this.flock();
		flock.addFirst(this);
		boolean seen = level.hasNearbyAlivePlayer(this.getX(), this.getY(), this.getZ(), UNSEEN);
		Vec3 way = new Vec3(0.35 * (this.late() - 0.5), 0.0, 1.0).normalize();
		int slot = 0;
		for (WildBird bird : flock) {
			if (seen && bird.canFly()) {
				bird.flight = new Flight(this.position(), way, slot++, level.getGameTime() + this.random.nextInt(REACTS), true);
			} else {
				bird.isGone(level, bird.position());
			}
		}
	}

	/** It is remembered by where it lived. */
	void isGone(final ServerLevel level, final Vec3 home) {
		AwayBirds.of(level).add(this, BlockPos.containing(home));
		this.discard();
	}

	/** Comes in high from the south. */
	void returnTo(final ServerLevel level, final Vec3 home) {
		Vec3 to = this.landingNear(level, home);
		if (to != null) {
			this.flight = new Flight(to, new Vec3(0.0, 0.0, -1.0), 0, level.getGameTime(), false);
		}
	}

	@Override
	public @Nullable SpawnGroupData finalizeSpawn(final ServerLevelAccessor level, final DifficultyInstance difficulty, final EntitySpawnReason reason, final @Nullable SpawnGroupData group) {
		this.settled = reason == EntitySpawnReason.SPAWN_ITEM_USE || reason == EntitySpawnReason.COMMAND || reason == EntitySpawnReason.DISPENSER;
		return super.finalizeSpawn(level, difficulty, reason, group);
	}

	/** From now on it stays, whatever the season. */
	public void settle() {
		this.settled = true;
	}

	// ---- the nest

	@Nullable BlockPos nest() {
		return this.nest;
	}

	/** Makes a nest and lays its eggs. The young come from there. */
	@Override
	protected void bear(final ServerLevel level, final WildAnimal father) {
		BlockPos place = this.placeForNest(level);
		if (place != null) {
			this.layIn(level, place);
		}
	}

	/** Public for the tests and pictures. */
	public void layIn(final ServerLevel level, final BlockPos place) {
		int eggs = 2 + this.random.nextInt(NestBlock.MOST - 1);
		level.setBlock(place, Wildlife.NEST.defaultBlockState().setValue(NestBlock.EGGS, eggs), Block.UPDATE_ALL);
		if (level.getBlockEntity(place) instanceof NestBlockEntity nest) {
			nest.laid(level, this.getType());
		}

		this.nest = place;
		this.setHomeTo(place, BREEDS_WITHIN);
	}

	private @Nullable BlockPos placeForNest(final ServerLevel level) {
		boolean inTrees = this.kind().has(Habit.PERCHES);
		for (int attempt = 0; attempt < NEST_TRIES; attempt++) {
			BlockPos column = this.blockPosition().offset(this.random.nextInt(2 * NEST_FAR + 1) - NEST_FAR, 0, this.random.nextInt(2 * NEST_FAR + 1) - NEST_FAR);
			if (!level.hasChunkAt(column)) {
				continue;
			}

			BlockPos place = level.getHeightmapPos(inTrees ? Heightmap.Types.MOTION_BLOCKING : Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
			BlockState there = level.getBlockState(place);
			boolean suits = inTrees == level.getBlockState(place.below()).is(BlockTags.LEAVES);
			if (suits && there.canBeReplaced() && there.getFluidState().isEmpty() && !there.is(Blocks.SNOW) && Wildlife.NEST.defaultBlockState().canSurvive(level, place)) {
				return place;
			}
		}

		return null;
	}

	@Override
	protected void addAdditionalSaveData(final ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("Settled", this.settled);
		output.storeNullable("Nest", BlockPos.CODEC, this.nest);
	}

	@Override
	protected void readAdditionalSaveData(final ValueInput input) {
		super.readAdditionalSaveData(input);
		this.settled = input.getBooleanOr("Settled", false);
		this.nest = input.read("Nest", BlockPos.CODEC).orElse(null);
	}
}
