package dev.trashpanda.fromashes.youngtrees;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.trashpanda.fromashes.core.Ashes;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityDataRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializer;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

/** A young tree for the second that it takes to come down. It is saved like any other, so a tree that falls while the world is closed still lands. */
public final class FallingTree extends Entity {
	/**
	 * @param tree  as it was before
	 * @param hits  when something stops it
	 * @param rests where it stays
	 */
	private record Way(LeaningTree tree, Pose hits, Pose rests) {
		private static final Codec<Way> CODEC = RecordCodecBuilder.create(way -> way.group(
			LeaningTree.CODEC.fieldOf("tree").forGetter(Way::tree),
			Pose.CODEC.fieldOf("hits").forGetter(Way::hits),
			Pose.CODEC.fieldOf("rests").forGetter(Way::rests)
		).apply(way, Way::new));
		private static final EntityDataSerializer<Way> SERIALIZER = EntityDataSerializer.forValueType(ByteBufCodecs.fromCodecWithRegistries(CODEC));

		private int hitsAfter() {
			double far = Math.max((this.tree.pose().angle() - this.hits.angle()) / 90.0, Math.abs(this.tree.pose().y() - this.hits.y()) * FALLS_DEEPER);
			far = Math.max(far, Math.abs(this.tree.pose().bent() - this.hits.bent()) / 90.0);
			int ticks = SOONEST;
			while (turned(ticks) < far && ticks < LATEST) {
				ticks++;
			}

			return ticks;
		}

		private int restsAfter() {
			return this.hitsAfter() + (this.hits.equals(this.rests) ? 0 : Labour.PIVOTS);
		}
	}

	private static final EntityDataAccessor<BlockState> LEAF = SynchedEntityData.defineId(FallingTree.class, EntityDataSerializers.BLOCK_STATE);
	/** Where it has leaves, a bit for each: the trunk's own column and the four beside it, from the foot up. */
	private static final EntityDataAccessor<Long> CROWN = SynchedEntityData.defineId(FallingTree.class, EntityDataSerializers.LONG);
	private static final EntityDataAccessor<Way> WAY = SynchedEntityData.defineId(FallingTree.class, Way.SERIALIZER);
	private static final int COLUMNS = 5;
	private static final int HIGHEST = 12;
	private static final double FALLS_DEEPER = 0.25;
	private static final int SOONEST = 3;
	private static final int LATEST = 60;

	/** Before the registries are closed. */
	static void register() {
		FabricEntityDataRegistry.register(Ashes.id("falling_young_tree"), Way.SERIALIZER);
	}

	private int age;
	/** What of it has happened already: 0 it falls, 1 it struck something, 2 it is in the world again. */
	private int done;

	public FallingTree(final EntityType<? extends FallingTree> type, final Level level) {
		super(type, level);
		this.noPhysics = true;
	}

	/** @param crown its leaves as they stood, or nothing if it lay already */
	FallingTree(final ServerLevel level, final LeaningTree tree, final Fall fall, final Map<BlockPos, BlockState> crown) {
		this(YoungTrees.FALLING, level);
		this.setPos(Vec3.atBottomCenterOf(tree.foot()));
		this.entityData.set(LEAF, crown.values().stream().findFirst().orElse(tree.kind().leaves().defaultBlockState()));
		this.entityData.set(WAY, new Way(tree, fall.hits(), fall.rests()));
		long bits = 0L;
		for (BlockPos leaf : crown.keySet()) {
			BlockPos from = leaf.subtract(tree.foot());
			for (int column = 0; column < COLUMNS; column++) {
				BlockPos beside = column(column);
				if (beside.getX() == from.getX() && beside.getZ() == from.getZ() && from.getY() >= 0 && from.getY() < HIGHEST) {
					bits |= 1L << from.getY() * COLUMNS + column;
				}
			}
		}

		this.entityData.set(CROWN, bits);
	}

	private static BlockPos column(final int number) {
		return number == 0 ? BlockPos.ZERO : BlockPos.ZERO.relative(Direction.from2DDataValue(number - 1));
	}

	@Override
	protected void defineSynchedData(final SynchedEntityData.Builder data) {
		data.define(LEAF, YoungTree.OAK.leaves().defaultBlockState());
		data.define(CROWN, 0L);
		data.define(WAY, new Way(new LeaningTree(YoungTree.OAK, Direction.NORTH, BlockPos.ZERO, 0, Piece.tree(1), Pose.STANDS), Pose.STANDS, Pose.STANDS));
	}

	public LeaningTree tree() {
		return this.entityData.get(WAY).tree;
	}

	/** Slow at first, as every tree. 1 is flat on the ground. */
	private static double turned(final float ticks) {
		double time = ticks / Labour.FALLS;
		return time * time * (0.35 + 0.65 * time);
	}

	/** How it lies in the air now. */
	public Pose pose(final float partialTicks) {
		Way way = this.entityData.get(WAY);
		float time = this.age + partialTicks;
		int hits = way.hitsAfter();
		if (time < hits) {
			return way.tree.pose().to(way.hits, (float) Math.min(1.0, turned(time) / turned(hits)));
		}

		int rests = way.restsAfter();
		float bends = rests == hits ? 1.0F : Math.min(1.0F, (time - hits) / (rests - hits));
		return way.hits.to(way.rests, bends * bends);
	}

	/** In ticks. Below zero when it is past. */
	public float untilStruck() {
		return this.entityData.get(WAY).hitsAfter() - this.age;
	}

	/** Whether it stands no more and shows how it will lie. */
	public boolean struck(final float partialTicks) {
		return this.age + partialTicks >= this.entityData.get(WAY).hitsAfter();
	}

	/** Whether the world shows it again. It is drawn a moment longer, until that is sure. */
	public boolean lies(final float partialTicks) {
		return this.age + partialTicks >= this.entityData.get(WAY).restsAfter() + 2;
	}

	/** What is left of the leaves as they stood, from 1 to 0. */
	public float leaves(final float partialTicks) {
		return Math.clamp(1.0F - (this.age + partialTicks - this.entityData.get(WAY).hitsAfter()) / Labour.SETTLES, 0.0F, 1.0F);
	}

	/** Its trunk and its leaves as they stood, seen from its foot. Empty if it lay already. */
	public Map<BlockPos, BlockState> parts() {
		Map<BlockPos, BlockState> parts = new HashMap<>();
		LeaningTree tree = this.tree();
		if (!tree.pose().equals(Pose.STANDS)) {
			return parts;
		}

		int length = tree.pieces().size();
		BlockState leaf = this.entityData.get(LEAF);
		long bits = this.entityData.get(CROWN);
		for (int y = 0; y < HIGHEST; y++) {
			for (int column = 0; column < COLUMNS; column++) {
				if ((bits & 1L << y * COLUMNS + column) != 0) {
					int steps = (column == 0 ? 0 : 1) + Math.max(0, y - length + 1);
					parts.put(column(column).above(y), leaf.trySetValue(LeavesBlock.DISTANCE, Math.clamp(steps, 1, LeavesBlock.DECAY_DISTANCE)));
				}
			}
		}

		for (int y = 0; y < length; y++) {
			Part part = y == 0 ? Part.FOOT : y == length - 1 ? Part.TOP : Part.STEM;
			parts.put(BlockPos.ZERO.above(y), YoungTrees.TRUNK.defaultBlockState().setValue(YoungTrunkBlock.KIND, tree.kind()).setValue(YoungTrunkBlock.PART, part));
		}

		return parts;
	}

	@Override
	public void tick() {
		super.tick();
		this.age++;
		if (!(this.level() instanceof ServerLevel level)) {
			return;
		}

		Way way = this.entityData.get(WAY);
		if (this.done == 0 && this.age >= way.hitsAfter()) {
			this.done = 1;
			// Only now, because the world went on meanwhile.
			Fall fall = YoungTrees.strike(level, way.tree);
			if (fall == null) {
				this.discard();
				return;
			}

			way = new Way(way.tree, fall.hits(), fall.rests());
			this.entityData.set(WAY, way);
			this.age = way.hitsAfter();
		}

		if (this.done == 1 && this.age >= way.restsAfter()) {
			this.done = 2;
			YoungTrees.lie(level, way.tree.posed(way.rests));
		}

		if (this.age >= way.restsAfter() + Labour.SETTLES) {
			this.discard();
		}
	}

	@Override
	public boolean hurtServer(final ServerLevel level, final DamageSource source, final float damage) {
		return false;
	}

	@Override
	protected void addAdditionalSaveData(final ValueOutput output) {
		output.store("leaf", BlockState.CODEC, this.entityData.get(LEAF));
		output.store("way", Way.CODEC, this.entityData.get(WAY));
		output.putLong("crown", this.entityData.get(CROWN));
		output.putInt("age", this.age);
		output.putInt("done", this.done);
	}

	@Override
	protected void readAdditionalSaveData(final ValueInput input) {
		this.entityData.set(LEAF, input.read("leaf", BlockState.CODEC).orElse(YoungTree.OAK.leaves().defaultBlockState()));
		input.read("way", Way.CODEC).ifPresent(way -> this.entityData.set(WAY, way));
		this.entityData.set(CROWN, input.getLongOr("crown", 0L));
		this.age = input.getIntOr("age", 0);
		this.done = input.getIntOr("done", 0);
	}
}
