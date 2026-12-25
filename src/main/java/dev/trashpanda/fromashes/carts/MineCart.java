package dev.trashpanda.fromashes.carts;

import dev.trashpanda.fromashes.geology.GeologyBlocks;
import dev.trashpanda.fromashes.geology.Mineral;
import dev.trashpanda.fromashes.geology.Rock;
<<<<<<< HEAD
import dev.trashpanda.fromashes.hauling.Hauled;
||||||| dd993a5
=======
import dev.trashpanda.fromashes.geology.RockVariety;
>>>>>>> recipes-dyes
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LinearInterpolationHandler;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecartContainer;
import net.minecraft.world.entity.vehicle.minecart.OldMinecartBehavior;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** A wooden cart for hauling. You push it with both hands, load it like a bundle, and tie it to others with rope. */
public final class MineCart extends AbstractMinecartContainer implements Hauled {
	public static final int SLOTS = CartMenu.ROWS * 9;
	/** How high the load stands is sent as vanilla's display offset, from 0 to this. */
	public static final int HEIGHTS = 16;
	/** The entity at the other end of each rope, 0 for none. Only for drawing. */
	private static final EntityDataAccessor<Integer> ROPE_1 = SynchedEntityData.defineId(MineCart.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> ROPE_2 = SynchedEntityData.defineId(MineCart.class, EntityDataSerializers.INT);

	private static final double REACH = 2.6;
	/** What a player adds per tick to a single empty cart. A slope takes 0.0078, so two full carts go uphill only with help. */
	private static final double STRENGTH = 0.035;
	/** The larger, the less a load slows you down. With this, a full cart goes at two thirds of your pace. */
	private static final double LIGHT = 4.0;
	/** From here on you hear it: a cart that is half full. */
	private static final double HEAVY = 2.0;
	/** From the middle of a cart to somebody who pushes it, at the end and at the side. */
	private static final double BEHIND = 1.2;
	private static final double BESIDE = 0.95;
	/** And a little more, so that the feet are up before they reach the next step of a slope. */
	private static final double HALF_A_PLAYER = 0.45;
	private static final double STEP = 0.1;
	private static final double RIM = 0.75;
	private static final double LOAD_WEIGHS = 2.0;
	/** The part of its speed a cart keeps each tick, unless the rail says something else. */
	private static final double ROLLS = 0.985;
	private static final int LOST_AFTER = 200;

	private NonNullList<ItemStack> items = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
	private final List<Link> links = new ArrayList<>(2);
	private Train train;
	private int missing;
	private long creaks;

	public MineCart(final EntityType<? extends MineCart> type, final Level level) {
		super(type, level);
	}

	@Override
	protected void defineSynchedData(final SynchedEntityData.Builder data) {
		super.defineSynchedData(data);
		data.define(ROPE_1, 0);
		data.define(ROPE_2, 0);
	}

	// Moving

	@Override
	public void tick() {
		if (!(this.level() instanceof ServerLevel level)) {
			super.tick();
			return;
		}

		if (this.tickCount % 5 == 0) {
			this.catchItems(level);
			this.showLoad();
		}

		if (this.links.isEmpty()) {
			super.tick();
			return;
		}

		Train whole = this.train(level);
		if (whole == null) {
			this.setDeltaMovement(Vec3.ZERO);
			this.standStill();
			this.waitForOthers(level);
			return;
		}

		this.missing = 0;
		whole.tick(level);
		if (!whole.isLedBy(this)) {
			this.standStill();
		}
	}

	/** One tick of rolling by the normal rules. For the leader of a train. */
	void roll() {
		super.tick();
	}

	private void standStill() {
		this.setHurtTime(Math.max(0, this.getHurtTime() - 1));
		this.setDamage(Math.max(0.0F, this.getDamage() - 1.0F));
		this.checkBelowWorld();
	}

	void pulledTo(final Vec3 onTrail) {
		// Where a slope ends, the straight line between two points of the trail runs just below the rail.
		BlockPos block = BlockPos.containing(onTrail);
		boolean below = !BaseRailBlock.isRail(this.level(), block) && !BaseRailBlock.isRail(this.level(), block.below()) && BaseRailBlock.isRail(this.level(), block.above());
		Vec3 target = below ? new Vec3(onTrail.x, block.getY() + 1.0625, onTrail.z) : onTrail;
		Vec3 moved = target.subtract(this.position());
		this.setOnRails(BaseRailBlock.isRail(this.level(), this.getCurrentBlockPosOrRailBelow()));
		this.setPos(target);
		this.setDeltaMovement(moved);
		this.resetFallDistance();
		if (moved.horizontalDistanceSqr() > 0.0001) {
			this.setYRot((float) (Mth.atan2(-moved.z, -moved.x) * Mth.RAD_TO_DEG));
		}
	}

	private Train train(final ServerLevel level) {
		if (this.train == null || !this.train.isWhole()) {
			this.train = Train.of(this, level);
			if (this.train != null) {
				for (Link link : this.links) {
					if (level.getEntity(link.other()) instanceof MineCart other) {
						other.share(this.train, level);
					}
				}
			}
		}

		return this.train;
	}

	private void share(final Train whole, final ServerLevel level) {
		if (this.train != whole && whole.contains(this)) {
			this.train = whole;
			this.links.forEach(link -> {
				if (level.getEntity(link.other()) instanceof MineCart other) {
					other.share(whole, level);
				}
			});
		}
	}

	private void forgetTrain() {
		this.train = null;
	}

	/** The rest of the train may still be loading. If it is gone for good, the rope falls. */
	private void waitForOthers(final ServerLevel level) {
		if (++this.missing < LOST_AFTER || this.missing % 20 != 0) {
			return;
		}

		for (int x = -3; x <= 3; x += 6) {
			for (int z = -3; z <= 3; z += 6) {
				if (!level.areEntitiesLoaded(ChunkPos.pack(this.blockPosition().offset(x, 0, z)))) {
					return;
				}
			}
		}

		for (Link link : List.copyOf(this.links)) {
			if (!(level.getEntity(link.other()) instanceof MineCart)) {
				this.untie(link, level);
			}
		}
	}

	double mass() {
		return 1.0 + LOAD_WEIGHS * Load.share(this);
	}

	/** Horizontal direction in which this cart wants to roll, or zero on flat track. */
	Vec3 downhill() {
		BlockState rail = this.level().getBlockState(this.getCurrentBlockPosOrRailBelow());
		if (!BaseRailBlock.isRail(rail)) {
			return Vec3.ZERO;
		}

		RailShape shape = rail.getValue(((BaseRailBlock) rail.getBlock()).getShapeProperty());
		return switch (shape) {
			case ASCENDING_EAST -> new Vec3(-1.0, 0.0, 0.0);
			case ASCENDING_WEST -> new Vec3(1.0, 0.0, 0.0);
			case ASCENDING_NORTH -> new Vec3(0.0, 0.0, 1.0);
			case ASCENDING_SOUTH -> new Vec3(0.0, 0.0, -1.0);
			default -> Vec3.ZERO;
		};
	}

	@Override
	protected Vec3 applyNaturalSlowdown(final Vec3 movement) {
		CartRail rail = this.rail();
		double keep = (rail != null ? rail.keeps() : ROLLS) * (this.isInWater() ? 0.95 : 1.0);
		double speed = movement.horizontalDistance() * keep;
		// What a slope adds beyond the top speed is lost, or it would come back as a long run at the bottom.
		if (rail != null && speed > rail.fastest()) {
			keep *= rail.fastest() / speed;
		}

		return movement.multiply(keep, 0.0, keep);
	}

	@Override
	protected double getMaxSpeed(final ServerLevel level) {
		double fastest = super.getMaxSpeed(level);
		CartRail rail = this.rail();
		return rail != null ? Math.min(rail.fastest(), fastest) : fastest;
	}

	/** Null on vanilla's rails, and beside the track. */
	private @Nullable CartRail rail() {
		return this.level().getBlockState(this.getCurrentBlockPosOrRailBelow()).getBlock() instanceof CartRail rail ? rail : null;
	}

	/** Bumping into a cart does nothing. Whoever wants to move it takes hold of it. */
	@Override
	public void push(final Entity entity) {
		if (this.level().isClientSide() || entity instanceof Player || entity instanceof MineCart other && this.train != null && this.train.contains(other)) {
			return;
		}

		super.push(entity);
	}

	/** Whoever stands behind a cart does not stop it. Those who pull it would, because the server hears a little late where they are. */
	@Override
	public boolean canCollideWith(final Entity entity) {
		return !(entity instanceof Player) && super.canCollideWith(entity);
	}

	/** One tick longer than news of a cart takes. Then neither the cart nor whoever walks with it stops when a message is late. */
	@Override
	protected InterpolationHandler createInterpolationHandler() {
		return useExperimentalMovement(this.level()) ? super.createInterpolationHandler() : LinearInterpolationHandler.create(this, 4);
	}

	@Override
	public void push(final double x, final double y, final double z) {
		if (this.train != null && !this.links.isEmpty()) {
			this.train.push(this, x, z);
		} else {
			super.push(x, y, z);
		}
	}

	// Pushing by hand

	/** The way the cart can go, flat and of length one. */
	private Vec3 axis() {
		Vec3 along = this.getBehavior() instanceof OldMinecartBehavior rails ? along(rails, this.position()) : null;
		if (along != null) {
			return along;
		}

		float yaw = this.getYRot() * Mth.DEG_TO_RAD;
		return new Vec3(Mth.cos(yaw), 0.0, Mth.sin(yaw));
	}

	/** The direction of the rail under a spot, null beside the track. */
	private static @Nullable Vec3 along(final OldMinecartBehavior rails, final Vec3 at) {
		Vec3 front = rails.getPosOffs(at.x, at.y, at.z, 0.1);
		Vec3 back = rails.getPosOffs(at.x, at.y, at.z, -0.1);
		Vec3 along = front == null || back == null ? Vec3.ZERO : front.subtract(back).multiply(1.0, 0.0, 1.0);
		return along.lengthSqr() < 1.0E-6 ? null : along.normalize();
	}

	private static Vec3 facing(final Vec3 way, final Vec3 toward) {
		return way.dot(toward) < 0.0 ? way.reverse() : way;
	}

	/** Between two carts there is no room to stand. */
	@Override
	public boolean isHeldAtTheSide(final Vec3 holder) {
		Vec3 toCart = this.position().subtract(holder).multiply(1.0, 0.0, 1.0);
		Vec3 axis = this.axis();
		if (Math.abs(toCart.dot(axis)) < 0.707 * toCart.length()) {
			return true;
		}

		AABB room = this.getBoundingBox().move(facing(axis, toCart).scale(-BEHIND));
		return !this.level().getEntitiesOfClass(MineCart.class, room.deflate(0.3), other -> other != this).isEmpty();
	}

	/** At an end you walk on the track, around the same corners and up the same slopes. */
	@Override
	public Stand stand(final Vec3 holder, final boolean side) {
		Vec3 here = this.position();
		Vec3 toCart = here.subtract(holder).multiply(1.0, 0.0, 1.0);
		Vec3 axis = this.axis();
		if (side) {
			Vec3 toward = facing(new Vec3(-axis.z, 0.0, axis.x), toCart);
			return new Stand(here.subtract(toward.scale(BESIDE)), toward, false);
		}

		Vec3 back = facing(axis, toCart).reverse();
		Vec3 at = here;
		Vec3 feet = here;
		double floor = Double.NEGATIVE_INFINITY;
		boolean climbs = false;
		for (int step = 1; step * STEP <= BEHIND + HALF_A_PLAYER; step++) {
			Vec3 next = null;
			Vec3 along = this.getBehavior() instanceof OldMinecartBehavior rails ? along(rails, at) : null;
			if (along != null) {
				back = facing(along, back);
				next = ((OldMinecartBehavior) this.getBehavior()).getPosOffs(at.x, at.y, at.z, along.dot(back) > 0.0 ? STEP : -STEP);
			}

			at = next == null ? at.add(back.scale(STEP)) : next;
			feet = step * STEP <= BEHIND ? at : feet;
			if (step * STEP >= BEHIND - HALF_A_PLAYER && next != null) {
				floor = Math.max(floor, at.y - 0.0625);
				climbs = true;
			}
		}

		Vec3 toward = here.subtract(feet).multiply(1.0, 0.0, 1.0);
		return new Stand(climbs ? new Vec3(feet.x, floor, feet.z) : feet, toward.lengthSqr() < 1.0E-4 ? back.reverse() : toward.normalize(), climbs);
	}

	@Override
	public Vec3 grip(final Vec3 holder) {
		Vec3 toHolder = holder.subtract(this.position()).multiply(1.0, 0.0, 1.0).normalize();
		double edge = Math.abs(toHolder.dot(this.axis())) > 0.707 ? 0.6 : 0.45;
		return this.position().add(toHolder.x * edge, RIM, toHolder.z * edge);
	}

	@Override
	public boolean isOneLoadWith(final Entity other) {
		return other == this || other instanceof MineCart cart && this.train != null && !this.links.isEmpty() && this.train.contains(cart);
	}

	/**
	 * Hands bring a cart to walking speed and keep it there, uphill and downhill, as far as they are strong enough. A heavy one gets there
	 * slowly, and is never pushed as fast.
	 */
	@Override
	public float haul(final ServerPlayer player, final boolean side, final Vec3 walk, final double pace, final int hands) {
		Train whole = this.links.isEmpty() ? null : this.train;
		double mass = whole != null ? whole.mass() : this.mass();
		Vec3 toCart = this.position().subtract(player.position()).multiply(1.0, 0.0, 1.0).normalize();
		Vec3 way = facing(this.axis(), side ? walk : toCart);
		double wish = walk.dot(side ? way : toCart);
		double most = Math.min(pace * LIGHT / (LIGHT - 1.0 + mass / hands), this.getMaxSpeed((ServerLevel) this.level()));
		double wanted = Math.abs(wish) < 0.25 ? 0.0 : Math.signum(wish) * most;
		double speed = whole != null ? whole.speed(this, way) : this.getDeltaMovement().dot(way);
		double strength = STRENGTH / mass;
		// The slope pulls before the cart moves, so hands that hold it have to be there first.
		double pull = whole != null ? whole.pull(this, way) : Train.SLOPE * this.downhill().dot(way);
		double change = Math.clamp(wanted - speed - pull, -strength, strength);
		if (change != 0.0) {
			this.push(way.x * change, 0.0, way.z * change);
		}

		float effort = (float) (Math.abs(change) / strength);
		if (mass >= HEAVY && (Math.abs(speed) > 0.02 || wanted != 0.0 && effort > 0.9F)) {
			this.creak();
		}

		return effort;
	}

	private void creak() {
		long now = this.level().getGameTime();
		if (now >= this.creaks) {
			this.creaks = now + 25 + this.random.nextInt(30);
			this.level().playSound(null, this.getX(), this.getY(), this.getZ(), Carts.CREAK, SoundSource.NEUTRAL, 0.35F, 0.55F + this.random.nextFloat() * 0.2F);
		}
	}

	// Loading

	@Override
	public InteractionResult interact(final Player player, final InteractionHand hand, final Vec3 location) {
		ItemStack held = player.getItemInHand(hand);
		if (held.is(Carts.ROPES) && !player.isSecondaryUseActive()) {
			if (player instanceof ServerPlayer && this.level() instanceof ServerLevel level) {
				this.tie(player, held, level);
			}

			return InteractionResult.SUCCESS;
		}

		if (!player.isSecondaryUseActive()) {
			return super.interact(player, hand, location);
		}

		if (hand != InteractionHand.MAIN_HAND) {
			return InteractionResult.PASS;
		}

		if (held.isEmpty()) {
			if (this.level() instanceof ServerLevel level) {
				if (this.links.isEmpty()) {
					player.sendOverlayMessage(Component.translatable("message.from-ashes.cart.load", this.percent()));
				} else {
					List.copyOf(this.links).forEach(link -> this.untie(link, level));
				}
			}

			return InteractionResult.SUCCESS;
		}

		if (this.level() instanceof ServerLevel) {
			this.loadAll(player, held);
		}

		return InteractionResult.SUCCESS;
	}

	/** Everything of the kind in your hand goes in. */
	private void loadAll(final Player player, final ItemStack held) {
		ItemStack kind = held.copy();
		int before = Load.of(this);
		this.insert(held);
		Inventory inventory = player.getInventory();
		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			ItemStack stack = inventory.getItem(slot);
			if (kind.isStackable() && ItemStack.isSameItemSameComponents(kind, stack)) {
				this.insert(stack);
			}
		}

		if (Load.of(this) == before) {
			player.sendOverlayMessage(Component.translatable("message.from-ashes.cart.full"));
			return;
		}

		this.showLoad();
		this.thud();
		player.sendOverlayMessage(Component.translatable("message.from-ashes.cart.load", this.percent()));
	}

	/** Puts in what fits and takes it off the stack. */
	public boolean insert(final ItemStack stack) {
		int count = stack.getCount();
		for (int pass = 0; pass < 2; pass++) {
			for (int slot = 0; slot < SLOTS && !stack.isEmpty(); slot++) {
				ItemStack here = this.items.get(slot);
				boolean merges = pass == 0 && !here.isEmpty() && ItemStack.isSameItemSameComponents(here, stack);
				int moved = Math.min(stack.getCount(), Load.room(this, stack));
				if (merges && (moved = Math.min(moved, here.getMaxStackSize() - here.getCount())) > 0) {
					here.grow(moved);
					stack.shrink(moved);
				} else if (pass == 1 && here.isEmpty() && moved > 0) {
					this.items.set(slot, stack.split(moved));
				}
			}
		}

		return stack.getCount() < count;
	}

	/** Things that are thrown in stay in. */
	private void catchItems(final ServerLevel level) {
		for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, this.getBoundingBox().inflate(0.05, 0.1, 0.05), item -> !item.hasPickUpDelay() || item.getY() > this.getY() + 0.3)) {
			ItemStack stack = item.getItem().copy();
			if (this.insert(stack)) {
				item.setItem(stack);
				this.thud();
				if (stack.isEmpty()) {
					item.discard();
				}
			}
		}
	}

	private void thud() {
		this.level().playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.BARREL_CLOSE, SoundSource.NEUTRAL, 0.4F, 0.8F + this.random.nextFloat() * 0.2F);
	}

	private int percent() {
		return Math.round(100.0F * Load.share(this));
	}

	/** The load looks like what there is most of. */
	private void showLoad() {
		int load = Load.of(this);
		int height = load == 0 ? 0 : Math.max(1, HEIGHTS * load / Load.MOST);
		Map<Item, Integer> amounts = new HashMap<>();
		for (ItemStack stack : this.items) {
			if (!stack.isEmpty()) {
				amounts.merge(stack.getItem(), Load.of(stack.getMaxStackSize()) * stack.getCount(), Integer::sum);
			}
		}

		Optional<BlockState> most = amounts.entrySet().stream().max(Map.Entry.comparingByValue()).map(entry -> looks(entry.getKey()));
		if (this.getDisplayOffset() != height) {
			this.setDisplayOffset(height);
		}

		if (!this.getDisplayBlockState().equals(most.orElse(Blocks.AIR.defaultBlockState()))) {
			this.setCustomDisplayBlockState(most);
		}
	}

	private static BlockState looks(final Item item) {
		for (Mineral mineral : Mineral.values()) {
			if (GeologyBlocks.chunk(mineral) == item) {
				RockVariety richest = Arrays.stream(RockVariety.values()).max(Comparator.comparingInt(variety -> variety.percent(mineral))).orElseThrow();
				return GeologyBlocks.rock(richest).defaultBlockState();
			}
		}

		for (Rock rock : Rock.values()) {
			if (GeologyBlocks.chunk(rock) == item) {
				return GeologyBlocks.rock(rock).defaultBlockState();
			}
		}

		return item instanceof BlockItem block && block.getBlock().defaultBlockState().isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO)
			? block.getBlock().defaultBlockState()
			: Blocks.BARREL.defaultBlockState();
	}

	// Ropes

	List<Link> links() {
		return this.links;
	}

	public int roped() {
		return this.links.size();
	}

	/** The carts at the other ends, for drawing the ropes. */
	public int ropeTo(final int rope) {
		return this.getEntityData().get(rope == 0 ? ROPE_1 : ROPE_2);
	}

	private void tie(final Player player, final ItemStack rope, final ServerLevel level) {
		Train own = this.links.isEmpty() ? null : this.train(level);
		MineCart nearest = null;
		boolean tooLong = false;
		for (MineCart other : level.getEntitiesOfClass(MineCart.class, this.getBoundingBox().inflate(REACH), other -> other != this && other.links.size() < 2)) {
			Train theirs = other.links.isEmpty() ? null : other.train(level);
			if (own != null && own.contains(other) || other.distanceTo(this) > REACH) {
				continue;
			}

			if ((own == null ? 1 : own.size()) + (theirs == null ? 1 : theirs.size()) > Train.LONGEST) {
				tooLong = true;
			} else if (nearest == null || other.distanceToSqr(this) < nearest.distanceToSqr(this)) {
				nearest = other;
			}
		}

		if (this.links.size() >= 2 || nearest == null) {
			player.sendOverlayMessage(Component.translatable("message.from-ashes.cart." + (this.links.size() >= 2 ? "both_ends" : tooLong ? "too_long" : "alone"), Train.LONGEST));
			return;
		}

		ItemStack used = rope.consumeAndReturn(1, player);
		this.links.add(new Link(nearest.getUUID(), used.copy()));
		nearest.links.add(new Link(this.getUUID(), used.copy()));
		this.ropesChanged(level);
		nearest.ropesChanged(level);
		level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.LEAD_TIED, SoundSource.NEUTRAL, 0.8F, 1.0F);
		player.sendOverlayMessage(Component.translatable("message.from-ashes.cart.tied"));
	}

	private void untie(final Link link, final ServerLevel level) {
		if (!this.links.remove(link)) {
			return;
		}

		if (level.getEntity(link.other()) instanceof MineCart other) {
			other.links.removeIf(theirs -> theirs.other().equals(this.getUUID()));
			other.ropesChanged(level);
		}

		this.ropesChanged(level);
		this.spawnAtLocation(level, link.rope().copy());
		level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.LEAD_UNTIED, SoundSource.NEUTRAL, 0.8F, 1.0F);
	}

	private void ropesChanged(final ServerLevel level) {
		if (this.train != null) {
			// The others still hold the old one.
			for (Entity cart : level.getEntitiesOfClass(MineCart.class, this.getBoundingBox().inflate(Train.LONGEST * 2.0), this.train::contains)) {
				((MineCart) cart).forgetTrain();
			}
		}

		this.forgetTrain();
		this.showRopes(level);
	}

	private void showRopes(final ServerLevel level) {
		for (int rope = 0; rope < 2; rope++) {
			Entity other = rope < this.links.size() ? level.getEntity(this.links.get(rope).other()) : null;
			this.getEntityData().set(rope == 0 ? ROPE_1 : ROPE_2, other == null ? 0 : other.getId());
		}
	}

	void loaded(final ServerLevel level) {
		this.showRopes(level);
	}

	@Override
	public void remove(final RemovalReason reason) {
		if (reason.shouldDestroy() && this.level() instanceof ServerLevel level) {
			List.copyOf(this.links).forEach(link -> this.untie(link, level));
		}

		super.remove(reason);
	}

	// What vanilla wants to know

	@Override
	protected void addAdditionalSaveData(final ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.store("ropes", Link.CODEC.listOf(), List.copyOf(this.links));
	}

	@Override
	protected void readAdditionalSaveData(final ValueInput input) {
		super.readAdditionalSaveData(input);
		this.links.clear();
		this.links.addAll(input.read("ropes", Link.CODEC.listOf()).orElse(List.of()));
	}

	@Override
	public NonNullList<ItemStack> getItemStacks() {
		return this.items;
	}

	@Override
	public void clearItemStacks() {
		this.items = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
	}

	@Override
	public int getContainerSize() {
		return SLOTS;
	}

	@Override
	public boolean canPlaceItem(final int slot, final ItemStack stack) {
		return Load.room(this, stack) > 0;
	}

	@Override
	protected AbstractContainerMenu createMenu(final int id, final Inventory inventory) {
		return new CartMenu(id, inventory, this);
	}

	@Override
	protected Item getDropItem() {
		return Carts.CART_ITEM;
	}

	@Override
	public ItemStack getPickResult() {
		return new ItemStack(Carts.CART_ITEM);
	}

	@Override
	public int getDefaultDisplayOffset() {
		return 0;
	}
}
