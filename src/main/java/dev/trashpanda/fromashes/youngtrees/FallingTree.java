package dev.trashpanda.fromashes.youngtrees;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.syncher.EntityDataAccessor;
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
	private static final EntityDataAccessor<BlockState> LEAF = SynchedEntityData.defineId(FallingTree.class, EntityDataSerializers.BLOCK_STATE);
	private static final EntityDataAccessor<Integer> LENGTH = SynchedEntityData.defineId(FallingTree.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Direction> TO = SynchedEntityData.defineId(FallingTree.class, EntityDataSerializers.DIRECTION);
	private static final EntityDataAccessor<Integer> UP = SynchedEntityData.defineId(FallingTree.class, EntityDataSerializers.INT);
	/** How far it tips over. */
	private static final EntityDataAccessor<Float> ANGLE = SynchedEntityData.defineId(FallingTree.class, EntityDataSerializers.FLOAT);
	/** Where it has leaves, a bit for each: the trunk's own column and the four beside it, from the foot up. */
	private static final EntityDataAccessor<Long> CROWN = SynchedEntityData.defineId(FallingTree.class, EntityDataSerializers.LONG);
	private static final int COLUMNS = 5;
	private static final int HIGHEST = 12;

	private int age;

	public FallingTree(final EntityType<? extends FallingTree> type, final Level level) {
		super(type, level);
		this.noPhysics = true;
	}

	FallingTree(final ServerLevel level, final BlockPos foot, final YoungTree kind, final int length, final Fall fall, final Map<BlockPos, BlockState> crown) {
		this(YoungTrees.FALLING, level);
		this.setPos(Vec3.atBottomCenterOf(foot));
		this.entityData.set(LEAF, crown.values().stream().findFirst().orElse(kind.leaves().defaultBlockState()));
		this.entityData.set(LENGTH, length);
		this.entityData.set(TO, fall.to());
		this.entityData.set(UP, fall.angle() < 1.0F || fall.rests().getFirst() == Fall.OFF ? 0 : fall.rests().getFirst());
		this.entityData.set(ANGLE, fall.angle());
		long bits = 0L;
		for (BlockPos leaf : crown.keySet()) {
			BlockPos from = leaf.subtract(foot);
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
		data.define(LENGTH, 1);
		data.define(TO, Direction.NORTH);
		data.define(UP, 0);
		data.define(ANGLE, 1.0F);
		data.define(CROWN, 0L);
	}

	public YoungTree kind() {
		YoungTree kind = YoungTree.of(this.entityData.get(LEAF));
		return kind == null ? YoungTree.OAK : kind;
	}

	public int length() {
		return this.entityData.get(LENGTH);
	}

	public Direction to() {
		return this.entityData.get(TO);
	}

	/** How much higher it comes to lie than it stood. */
	public int up() {
		return this.entityData.get(UP);
	}

	/** How far down it is, from 0 to 1. Slow at first, as every tree, until something stops it. */
	public float fallen(final float partialTicks) {
		float time = Math.min(1.0F, (this.age + partialTicks) / Labour.FALLS);
		return Math.min(this.entityData.get(ANGLE), time * time * (0.35F + 0.65F * time));
	}

	/** Its trunk and its leaves as they stood, seen from its foot. */
	public Map<BlockPos, BlockState> parts() {
		Map<BlockPos, BlockState> parts = new HashMap<>();
		int length = this.length();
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
			parts.put(BlockPos.ZERO.above(y), YoungTrees.TRUNK.defaultBlockState().setValue(YoungTrunkBlock.KIND, this.kind()).setValue(YoungTrunkBlock.PART, part));
		}

		return parts;
	}

	@Override
	public void tick() {
		super.tick();
		this.age++;
		if (this.age >= Labour.FALLS && this.level() instanceof ServerLevel level) {
			this.discard();
			YoungTrees.land(level, this.blockPosition(), this.kind(), this.length(), this.to());
		}
	}

	@Override
	public boolean hurtServer(final ServerLevel level, final DamageSource source, final float damage) {
		return false;
	}

	@Override
	protected void addAdditionalSaveData(final ValueOutput output) {
		output.store("leaf", BlockState.CODEC, this.entityData.get(LEAF));
		output.putInt("length", this.length());
		output.store("to", Direction.CODEC, this.to());
		output.putInt("up", this.up());
		output.putFloat("angle", this.entityData.get(ANGLE));
		output.putLong("crown", this.entityData.get(CROWN));
		output.putInt("age", this.age);
	}

	@Override
	protected void readAdditionalSaveData(final ValueInput input) {
		this.entityData.set(LEAF, input.read("leaf", BlockState.CODEC).orElse(YoungTree.OAK.leaves().defaultBlockState()));
		this.entityData.set(LENGTH, input.getIntOr("length", 1));
		this.entityData.set(TO, input.read("to", Direction.CODEC).orElse(Direction.NORTH));
		this.entityData.set(UP, input.getIntOr("up", 0));
		this.entityData.set(ANGLE, input.getFloatOr("angle", 1.0F));
		this.entityData.set(CROWN, input.getLongOr("crown", 0L));
		this.age = input.getIntOr("age", 0);
	}
}
