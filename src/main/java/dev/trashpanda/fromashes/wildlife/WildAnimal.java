package dev.trashpanda.fromashes.wildlife;

import dev.trashpanda.fromashes.climate.Climate;
import dev.trashpanda.fromashes.climate.Season;
import dev.trashpanda.fromashes.climate.SeasonTime;
import dev.trashpanda.fromashes.climate.Seasons;
import dev.trashpanda.fromashes.core.AshesConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * An animal of our own. All of them share this class, what makes them different is in {@link Kind}. It lives by the calendar: young
 * are born in spring and grow up in a season, and antlers come and go, also while nobody is around.
 */
public class WildAnimal extends Animal {
	private static final EntityDataAccessor<Integer> POSTURE = SynchedEntityData.defineId(WildAnimal.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> ANTLERS = SynchedEntityData.defineId(WildAnimal.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> MALE = SynchedEntityData.defineId(WildAnimal.class, EntityDataSerializers.BOOLEAN);

	/** Generations it has lived with people. */
	private static final EntityDataAccessor<Integer> TAMENESS = SynchedEntityData.defineId(WildAnimal.class, EntityDataSerializers.INT);

	private static final EntityDataAccessor<Boolean> WINTER_COAT = SynchedEntityData.defineId(WildAnimal.class, EntityDataSerializers.BOOLEAN);

	/** Average of a day, in degrees, at which snow stays and a white coat is of use. */
	private static final float SNOW_STAYS = 3.0F;
	private static final float HOARDS_FROM = 0.3F;
	/** Average of a day at which there is nothing left to eat for one that sleeps through the winter. */
	private static final float NOTHING_GROWS = 8.0F;

	/** Ticks between two looks at the calendar. */
	private static final int CALENDAR = 100;
	private static final double HERD = 24.0;
	/** Part of its height up to which it walks through water instead of swimming. */
	private static final double WADES_TO = 0.55;
	/** Apart from the first of a group, which always is one. */
	private static final float MALES = 0.2F;
	private static final float BORN_MALE = 0.4F;
	private static final float YOUNG_IN_SPRING = 0.4F;
	private static final float YOUNG_IN_SUMMER = 0.2F;
	/** Part of a pose that is taken on in a tick. */
	private static final float MOVES = 0.18F;
	/** Ticks that a meal keeps it calm: half a day. */
	private static final int CALMED_BY_FOOD = 12_000;
	private static final int SNIFFS = 200;
	/** Ticks until a hunter is hungry again after a meal: a day. */
	private static final int FULL = 24_000;
	private static final int FIRST_HUNGER = 6_000;

	/** World time when it last looked at the calendar. */
	private long seen = -1L;
	/** Year in which it last had young. */
	private int littered;
	private boolean antlersKnown;
	/** Days on which somebody fed it, and the last of them. */
	private int meals;
	private long lastMeal = -1L;
	/** Trusts people for good. */
	private boolean familiar;
	/** Game time until which it does not mind people, because one of them fed it. */
	private long atEase;
	/** Year in which it last hid food. */
	private int hoarded;
	/** Game time until which it does not hunt, less than 0 before it is known. */
	private long full = -1L;
	/** It is the time to sleep through, and whether it does so right now. */
	private boolean sleepy;
	private boolean asleep;
	/** Moves exactly as its deltaMovement says: in the air, or up a tree. */
	private boolean loose;
	/** Set while the goals are made, which is before the fields get their first value. */
	private @Nullable ClimbGoal climbing;
	/** Only for drawing: how far it is into each posture. */
	private final float[] poses = new float[Posture.values().length];
	private final float[] posesBefore = new float[Posture.values().length];

	public WildAnimal(final EntityType<? extends WildAnimal> type, final Level level) {
		super(type, level);
		if (this.kind().has(Habit.WADES)) {
			this.setPathfindingMalus(PathType.WATER, 0.0F);
			this.setPathfindingMalus(PathType.WATER_BORDER, 0.0F);
		}
	}

	public Kind kind() {
		return Kind.of(this.getType());
	}

	/** What it does about people is added by the animals module, and bait by the traps. */
	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(0, new FloatGoal(this));
		this.goalSelector.addGoal(1, new PanicGoal(this, 1.8));
		this.goalSelector.addGoal(3, new BreedGoal(this, 1.0));
		this.goalSelector.addGoal(4, new TemptGoal(this, 1.1, this::isFood, false) {
			@Override
			public boolean canUse() {
				return WildAnimal.this.likesPeople() && super.canUse();
			}
		});
		this.goalSelector.addGoal(5, new KeepTogetherGoal(this));
		this.goalSelector.addGoal(5, new CallGoal(this));
		if (this.kind().has(Habit.CLIMBS)) {
			this.climbing = new ClimbGoal(this);
			this.goalSelector.addGoal(-1, this.climbing);
		}

		if (this.kind().has(Habit.GUARDS)) {
			this.goalSelector.addGoal(3, new GuardGoal(this));
		}

		if (this.kind().has(Habit.HUNTS)) {
			this.goalSelector.addGoal(2, new RestGoal(this, true));
			this.goalSelector.addGoal(4, new HuntGoal(this));
			this.goalSelector.addGoal(6, new RestGoal(this, false));
		}

		if (this.kind().has(Habit.PICKS_BERRIES)) {
			this.goalSelector.addGoal(5, new BerryGoal(this));
		}

		this.goalSelector.addGoal(6, this.kind().has(Habit.BROWSES) ? new BrowseGoal(this) : new GrazeGoal(this));
		this.goalSelector.addGoal(7, this.kind().has(Habit.WADES) ? new RandomStrollGoal(this, 0.8) : new WaterAvoidingRandomStrollGoal(this, 0.8));
		this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
	}

	@Override
	protected void defineSynchedData(final SynchedEntityData.Builder data) {
		super.defineSynchedData(data);
		data.define(POSTURE, 0);
		data.define(ANTLERS, 0);
		data.define(MALE, false);
		data.define(TAMENESS, 0);
		data.define(WINTER_COAT, false);
	}

	public Posture posture() {
		return Posture.byNumber(this.entityData.get(POSTURE));
	}

	public void setPosture(final Posture posture) {
		this.entityData.set(POSTURE, posture.ordinal());
	}

	/** Back to normal, unless something else has taken over by now. */
	public void leave(final Posture posture) {
		if (this.posture() == posture) {
			this.setPosture(Posture.CALM);
		}
	}

	/** A male in the season of the rut. */
	public boolean isInRut() {
		return this.isMale() && !this.isBaby() && Seasons.now(this.level()).season() == this.kind().calls();
	}

	public boolean isMale() {
		return this.entityData.get(MALE);
	}

	public void setMale(final boolean male) {
		this.entityData.set(MALE, male);
	}

	public Antlers antlers() {
		return Antlers.byNumber(this.entityData.get(ANTLERS));
	}

	public void setAntlers(final Antlers antlers) {
		this.entityData.set(ANTLERS, antlers.ordinal());
		this.antlersKnown = true;
	}

	public int tameness() {
		return this.entityData.get(TAMENESS);
	}

	public void setTameness(final int generations) {
		this.entityData.set(TAMENESS, generations);
	}

	public boolean hasWinterCoat() {
		return this.entityData.get(WINTER_COAT);
	}

	public void setWinterCoat(final boolean winter) {
		this.entityData.set(WINTER_COAT, winter);
	}

	/** Only hunters get hungry. */
	boolean isHungry() {
		if (this.full < 0L) {
			this.full = this.level().getGameTime() + this.random.nextInt(FIRST_HUNGER);
		}

		return this.level().getGameTime() >= this.full;
	}

	/** Public for the tests. */
	public void setHungry(final boolean hungry) {
		this.full = this.level().getGameTime() + (hungry ? 0 : FULL);
	}

	/** Whether it wants to sleep until spring. */
	final boolean isSleepy() {
		return this.sleepy;
	}

	/** Public for the tests and pictures. Its next look at the calendar changes it back. */
	public void setSleepy(final boolean sleepy) {
		this.sleepy = sleepy;
	}

	/** Fast asleep, so you may come very close. */
	public boolean isAsleep() {
		return this.asleep;
	}

	final void setAsleep(final boolean asleep) {
		this.asleep = asleep;
	}

	/** Whether it has a better way out than running, and takes it. way: where the others go. */
	public boolean escapes(final Player from, final Vec3 way) {
		return this.climbing != null && this.climbing.flee();
	}

	final boolean isLoose() {
		return this.loose;
	}

	final void setLoose(final boolean loose) {
		this.loose = loose;
	}

	/** Caught in a snare or a web. */
	final boolean isStuck() {
		return this.stuckSpeedMultiplier.lengthSqr() > 0.0;
	}

	@Override
	public void travel(final Vec3 input) {
		if (this.loose && this.isAlive()) {
			this.slip(this.getDeltaMovement());
		} else {
			super.travel(input);
		}
	}

	/** Through leaves, but not through anything else. */
	private void slip(final Vec3 way) {
		if (this.slipsThrough(this.getBoundingBox().move(way))) {
			this.setPos(this.position().add(way));
			this.setOnGround(false);
			this.horizontalCollision = false;
			this.verticalCollision = false;
			this.resetFallDistance();
		} else {
			this.move(MoverType.SELF, way);
		}
	}

	private boolean slipsThrough(final AABB room) {
		for (BlockPos pos : BlockPos.betweenClosed(room)) {
			BlockState state = this.level().getBlockState(pos);
			if (!state.is(BlockTags.LEAVES) && !state.getCollisionShape(this.level(), pos).isEmpty()) {
				return false;
			}
		}

		return true;
	}

	@Override
	public boolean causeFallDamage(final double distance, final float modifier, final DamageSource source) {
		return !this.kind().has(Habit.CLIMBS) && super.causeFallDamage(distance, modifier, source);
	}

	/** 1 for a wild one, less for every generation that was raised by people. */
	public float wildness() {
		return this.tameness() == 0 ? 1.0F : 1.0F - (float) this.tameness() / this.kind().generations();
	}

	/** For now, or for good. */
	public boolean likesPeople() {
		return this.familiar || this.level().getGameTime() < this.atEase;
	}

	/** For good. */
	public boolean isFamiliar() {
		return this.familiar;
	}

	/** Trusts people for good from now on. */
	public void befriend() {
		this.familiar = true;
	}

	/** Somebody hurt it. All the feeding was for nothing. */
	public void loseTrust() {
		this.familiar = false;
		this.atEase = 0L;
		this.meals = 0;
	}

	private long today() {
		return Math.floorDiv(this.level().getOverworldClockTime(), (long) SeasonTime.TICKS_PER_DAY);
	}

	private int mealsNeeded() {
		int needed = this.isBaby() ? this.kind().shy() / 2 : this.kind().shy();
		return Math.max(1, Math.round(needed * this.wildness()));
	}

	/** One that does not know people yet takes one meal a day, and gets used to them day by day. Afterwards feeding works as in vanilla. */
	@Override
	public InteractionResult mobInteract(final Player player, final InteractionHand hand) {
		ItemStack held = player.getItemInHand(hand);
		if (!this.isFood(held) || this.familiar && !this.isBaby()) {
			return super.mobInteract(player, hand);
		}

		if (!(this.level() instanceof ServerLevel level)) {
			return InteractionResult.CONSUME;
		}

		if (this.lastMeal == this.today()) {
			// Not hungry. It sniffs and turns away.
			this.atEase = Math.max(this.atEase, level.getGameTime() + SNIFFS);
			return InteractionResult.CONSUME;
		}

		this.usePlayerItem(player, hand, held);
		this.playEatingSound();
		this.eatFromHand(level);
		return InteractionResult.SUCCESS_SERVER;
	}

	/** Public for the tests. */
	public void eatFromHand(final ServerLevel level) {
		this.lastMeal = this.today();
		this.atEase = level.getGameTime() + CALMED_BY_FOOD;
		this.meals++;
		if (!this.familiar && this.meals >= this.mealsNeeded()) {
			this.befriend();
		}

		if (this.isBaby()) {
			this.ageUp(getSpeedUpSecondsWhenFeeding(-this.getAge()), true);
		}

		// One heart that it liked it, many when it is yours.
		level.sendParticles(ParticleTypes.HEART, this.getX(), this.getEyeY() + 0.3, this.getZ(), this.familiar ? 6 : 1, 0.3, 0.2, 0.3, 0.02);
	}

	@Override
	protected void playEatingSound() {
		this.playSound(SoundEvents.GENERIC_EAT.value(), 0.6F, 0.8F + 0.3F * this.random.nextFloat());
	}

	@Override
	public boolean canFallInLove() {
		return this.familiar && super.canFallInLove();
	}

	/** 0 to 1, for drawing. */
	public float pose(final Posture posture, final float partialTick) {
		return Mth.lerp(partialTick, this.posesBefore[posture.ordinal()], this.poses[posture.ordinal()]);
	}

	@Override
	public void tick() {
		super.tick();
		if (this.isDeadOrDying() && this.getPose() != Pose.DYING) {
			// Poses are not saved, and a carcass has to lie flat after loading too.
			this.setPose(Pose.DYING);
		}

		if (this.level().isClientSide()) {
			int now = this.posture().ordinal();
			for (int posture = 0; posture < this.poses.length; posture++) {
				this.posesBefore[posture] = this.poses[posture];
				this.poses[posture] += ((posture == now ? 1.0F : 0.0F) - this.poses[posture]) * MOVES;
			}
		}
	}

	@Override
	protected void customServerAiStep(final ServerLevel level) {
		super.customServerAiStep(level);
		if (this.seen < 0L || this.tickCount % CALENDAR == 0) {
			this.liveByCalendar(level);
		}
	}

	/** Public for the tests, which turn the pages themselves. */
	public void liveByCalendar(final ServerLevel level) {
		long now = level.getOverworldClockTime();
		// It has aged for as long as it was awake. The rest is time that was slept through, or that it was not loaded.
		boolean first = this.seen < 0L;
		long missed = first ? 0L : now - this.seen - CALENDAR;
		this.seen = now;
		if (missed > CALENDAR && this.canAgeUp()) {
			this.setAge((int) Math.min(0L, this.getAge() + missed));
		}

		SeasonTime date = Seasons.now(level);
		if (first) {
			// Those that breed in nests may start in the spring in which you meet them.
			this.littered = this.kind().flies() && date.season() == Season.SPRING ? date.year() - 1 : date.year();
			this.hoarded = date.year() - 1;
		}

		this.grow();
		this.growAntlers(level, date);
		this.changeCoat(level, date);
		this.hoard(level, date);
		this.sleepy = this.isTimeToSleep(level, date);
		if (this.littered < date.year() && date.season() == Season.SPRING && date.progress() > 0.7F * this.late()) {
			this.littered = date.year();
			this.giveBirth(level);
		}
	}

	/** 0 to 1, always the same for this animal, so that a herd does not do everything on the same day. */
	final float late() {
		return (this.getUUID().hashCode() & 0xFF) / 255.0F;
	}

	/** The females of some kinds stay smaller. */
	private void grow() {
		if (this.kind().female() != 1.0F) {
			this.getAttribute(Attributes.SCALE).setBaseValue(this.isMale() || this.isBaby() ? 1.0F : this.kind().female());
		}
	}

	/** Those that wade walk on the ground until the water reaches their back. */
	@Override
	public double getFluidJumpThreshold() {
		return this.kind().has(Habit.WADES) ? WADES_TO * this.getBbHeight() : super.getFluidJumpThreshold();
	}

	private void growAntlers(final ServerLevel level, final SeasonTime date) {
		Antlers now = this.kind().has(Habit.ANTLERS) && this.isMale() && !this.isBaby()
			? Antlers.at((date.season().ordinal() + date.progress()) / 4.0F, this.late()) : Antlers.NONE;
		if (this.antlersKnown) {
			for (int left = Antlers.fallen(this.antlers(), now); left > 0; left--) {
				this.shed(level);
			}
		}

		this.setAntlers(now);
	}

	private void changeCoat(final ServerLevel level, final SeasonTime date) {
		boolean time = date.season() == Season.WINTER || date.season() == Season.AUTUMN && date.progress() > 0.7F || date.season() == Season.SPRING && date.progress() < 0.2F;
		this.setWinterCoat(time && this.kind().has(Habit.WINTER_COAT) && !this.isBaby()
			&& Climate.outsideAllDay(level, this.blockPosition(), level.getOverworldClockTime()) < SNOW_STAYS);
	}

	private boolean isTimeToSleep(final ServerLevel level, final SeasonTime date) {
		boolean time = date.season() == Season.WINTER || date.season() == Season.AUTUMN && date.progress() > 0.75F + 0.2F * this.late()
			|| date.season() == Season.SPRING && date.progress() < 0.15F * this.late();
		return time && this.kind().has(Habit.WINTER_SLEEP) && Climate.outsideAllDay(level, this.blockPosition(), level.getOverworldClockTime()) < NOTHING_GROWS;
	}

	private void hoard(final ServerLevel level, final SeasonTime date) {
		boolean time = date.season() == Season.WINTER || date.season() == Season.AUTUMN && date.progress() > HOARDS_FROM + 0.5F * this.late();
		if (time && this.kind().has(Habit.HOARDS) && this.hoarded < date.year() && !this.isBaby() && this.onGround()) {
			this.hoarded = date.year();
			this.leaveBehind(level, Wildlife.STORE_BLOCK.defaultBlockState());
		}
	}

	/** Puts a block on the ground next to it. */
	private boolean leaveBehind(final ServerLevel level, final BlockState thing) {
		for (BlockPos pos : BlockPos.withinManhattan(this.blockPosition(), 2)) {
			BlockState there = level.getBlockState(pos);
			if (there.canBeReplaced() && there.getFluidState().isEmpty() && !there.is(thing.getBlock()) && thing.canSurvive(level, pos)) {
				level.setBlock(pos, thing, Block.UPDATE_ALL);
				return true;
			}
		}

		return false;
	}

	/** Lies there until somebody finds it. */
	private void shed(final ServerLevel level) {
		Direction way = Direction.from2DDataValue(this.random.nextInt(4));
		Item kind = Wildlife.antlerOf(this.getType());
		BlockState antler = Block.byItem(kind).defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, way);
		if (!this.leaveBehind(level, antler)) {
			this.spawnAtLocation(level, new ItemStack(kind));
		}
	}

	private void giveBirth(final ServerLevel level) {
		if (this.isMale() || this.isBaby()) {
			return;
		}

		List<WildAnimal> herd = this.herd(HERD);
		WildAnimal father = herd.stream().filter(other -> other.isMale() && !other.isBaby()).findFirst().orElse(null);
		if (father == null && this.kind().has(Habit.LONER)) {
			// He came by last year, and has long gone his own way.
			father = this;
		}

		if (herd.size() + 1 < this.kind().family() && father != null && this.random.nextFloat() < this.kind().fertile()) {
			this.bear(level, father);
		}
	}

	/** The young come into the world. */
	protected void bear(final ServerLevel level, final WildAnimal father) {
		Animal young = (Animal) this.getBreedOffspring(level, father);
		if (young != null) {
			young.setBaby(true);
			young.snapTo(this.getX(), this.getY(), this.getZ(), this.getYRot(), 0.0F);
			Wildlife.BORN.invoker().onBorn(this, young);
			level.addFreshEntity(young);
		}
	}

	/** Its own kind around it, without itself. */
	List<WildAnimal> herd(final double range) {
		return this.level().getEntitiesOfClass(WildAnimal.class, this.getBoundingBox().inflate(range, 8.0, range),
			other -> other != this && other.getType() == this.getType() && other.isAlive());
	}

	@Override
	public @Nullable SpawnGroupData finalizeSpawn(final ServerLevelAccessor level, final DifficultyInstance difficulty, final EntitySpawnReason reason, final @Nullable SpawnGroupData group) {
		SeasonTime date = Seasons.now(level.getLevel());
		AgeableMobGroupData herd = group instanceof AgeableMobGroupData known ? known : this.kind().has(Habit.LONER) ? new MotherAndYoung(this) : new AgeableMobGroupData(switch (date.season()) {
			case SPRING -> YOUNG_IN_SPRING;
			case SUMMER -> YOUNG_IN_SUMMER;
			default -> 0.0F;
		});
		boolean alone = reason == EntitySpawnReason.SPAWN_ITEM_USE || reason == EntitySpawnReason.COMMAND;
		if (herd instanceof MotherAndYoung family) {
			this.setMale(level.getRandom().nextFloat() < 0.5F);
			if (family.mother != this) {
				family.mother.setMale(false);
			}

			return super.finalizeSpawn(level, difficulty, reason, herd);
		}

		this.setMale(!alone && herd.getGroupSize() == 0 || level.getRandom().nextFloat() < (alone ? 0.5F : MALES));
		return super.finalizeSpawn(level, difficulty, reason, herd);
	}

	/** The first of a group is grown up, all others are hers. */
	private static final class MotherAndYoung extends AgeableMobGroupData {
		private final WildAnimal mother;

		private MotherAndYoung(final WildAnimal mother) {
			super(1.0F);
			this.mother = mother;
		}
	}

	@Override
	public @Nullable AgeableMob getBreedOffspring(final ServerLevel level, final AgeableMob partner) {
		int tameness = partner instanceof WildAnimal other ? Math.min(this.tameness(), other.tameness()) : this.tameness();
		// Only those that grow up among people change.
		if (this.familiar && this.kind().tamed() != null) {
			tameness++;
			if (tameness >= this.kind().generations()) {
				Animal farmed = this.kind().tamed().create(level, EntitySpawnReason.BREEDING);
				if (farmed != null) {
					farmed.finalizeSpawn(level, level.getCurrentDifficultyAt(this.blockPosition()), EntitySpawnReason.BREEDING, null);
				}

				return farmed;
			}
		}

		if (!(this.getType().create(level, EntitySpawnReason.BREEDING) instanceof WildAnimal young)) {
			return null;
		}

		young.setMale(this.random.nextFloat() < BORN_MALE);
		young.setTameness(tameness);
		return young;
	}

	@Override
	public boolean canMate(final Animal partner) {
		return super.canMate(partner) && partner.getType() == this.getType() && ((WildAnimal) partner).isMale() != this.isMale();
	}

	/** Grown up after a season. */
	@Override
	protected int getBabyStartAge() {
		return -AshesConfig.get().daysPerSeason * SeasonTime.TICKS_PER_DAY;
	}

	@Override
	public boolean isFood(final ItemStack stack) {
		return stack.is(this.kind().food());
	}

	@Override
	public EntityDimensions getDefaultDimensions(final Pose pose) {
		Kind kind = this.kind();
		return this.isBaby() ? kind.young() : pose == Pose.DYING ? kind.carcass() : kind.adult();
	}

	/** A body that lies is wider than one that stands. The game makes room for it by lifting it, and it would hop when it dies. */
	@Override
	public boolean fudgePositionAfterSizeChange(final EntityDimensions before) {
		double ground = this.getY();
		boolean fits = super.fudgePositionAfterSizeChange(before);
		double lifted = this.getY() - ground;
		if (this.getPose() == Pose.DYING && lifted > 0.0 && this.level().noCollision(this, this.getBoundingBox().move(0.0, -lifted, 0.0))) {
			this.setPos(this.getX(), ground, this.getZ());
		}

		return fits;
	}

	/** You look for herds from hill to hill, so they are drawn from further away than a cow. */
	@Override
	public boolean shouldRenderAtSqrDistance(final double distance) {
		return super.shouldRenderAtSqrDistance(distance / 4.0);
	}

	private Kind.Voice voice() {
		return this.isBaby() ? this.kind().squeak() : this.kind().voice();
	}

	@Override
	public float getVoicePitch() {
		return this.voice().pitch() * (0.92F + 0.16F * this.random.nextFloat());
	}

	@Override
	protected @Nullable SoundEvent getAmbientSound() {
		return Kind.sound(this.voice().ambient());
	}

	@Override
	public int getAmbientSoundInterval() {
		return 400;
	}

	@Override
	protected @Nullable SoundEvent getHurtSound(final DamageSource source) {
		return Kind.sound(this.voice().hurt());
	}

	@Override
	protected @Nullable SoundEvent getDeathSound() {
		return Kind.sound(this.voice().death());
	}

	@Override
	protected void playStepSound(final BlockPos pos, final BlockState state) {
		this.say(this.voice().step(), 0.15F, 1.0F);
	}

	/** The moment it turns on somebody. */
	public void soundAngry() {
		this.say(this.voice().angry(), 1.0F, this.getVoicePitch());
	}

	/** Heard from far away: every step above 1 is another 16 blocks. */
	void soundCall() {
		this.say(this.voice().call(), 4.0F, this.getVoicePitch());
	}

	void soundTakeOff() {
		this.playSound(SoundEvents.BAT_TAKEOFF, 0.8F, this.kind().wings().pitch() * (0.9F + 0.2F * this.random.nextFloat()));
	}

	void soundWings() {
		this.playSound(SoundEvents.PHANTOM_FLAP, 0.25F, 1.5F * this.kind().wings().pitch());
	}

	void soundSnore() {
		this.playSound(SoundEvents.FOX_SLEEP, 0.7F, 0.45F + 0.1F * this.random.nextFloat());
	}

	private void say(final @Nullable String name, final float volume, final float pitch) {
		SoundEvent sound = Kind.sound(name);
		if (sound != null) {
			this.playSound(sound, volume, pitch);
		}
	}

	@Override
	protected void addAdditionalSaveData(final ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("Male", this.isMale());
		output.putLong("Seen", this.seen);
		output.putInt("Littered", this.littered);
		output.putInt("Tameness", this.tameness());
		output.putInt("Hoarded", this.hoarded);
		output.putBoolean("WinterCoat", this.hasWinterCoat());
		output.putLong("Full", this.full);
		output.putInt("Meals", this.meals);
		output.putLong("LastMeal", this.lastMeal);
		output.putBoolean("Familiar", this.familiar);
		output.putLong("AtEase", this.atEase);
		if (this.antlersKnown) {
			output.putInt("Antlers", this.antlers().ordinal());
		}
	}

	@Override
	protected void readAdditionalSaveData(final ValueInput input) {
		super.readAdditionalSaveData(input);
		this.setMale(input.getBooleanOr("Male", false));
		this.seen = input.getLongOr("Seen", -1L);
		this.littered = input.getIntOr("Littered", 0);
		this.hoarded = input.getIntOr("Hoarded", 0);
		this.setWinterCoat(input.getBooleanOr("WinterCoat", false));
		this.setTameness(Math.clamp(input.getIntOr("Tameness", 0), 0, Math.max(0, this.kind().generations() - 1)));
		this.full = input.getLongOr("Full", -1L);
		this.meals = input.getIntOr("Meals", 0);
		this.lastMeal = input.getLongOr("LastMeal", -1L);
		this.familiar = input.getBooleanOr("Familiar", false);
		this.atEase = input.getLongOr("AtEase", 0L);
		input.getInt("Antlers").ifPresent(number -> this.setAntlers(Antlers.byNumber(number)));
	}
}
