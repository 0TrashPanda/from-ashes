package dev.trashpanda.fromashes.wildlife;

import dev.trashpanda.fromashes.climate.SeasonTime;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

import java.util.List;

/** Knows whose eggs these are and when they hatch. */
public final class NestBlockEntity extends BlockEntity {
	private static final TagKey<Block> STRONG_HEAT = Ashes.blockTag("strong_heat");
	private static final TagKey<Block> WEAK_HEAT = Ashes.blockTag("weak_heat");
	private static final int FIRE_REACHES = 3;
	private static final double MOTHER_NEAR = 24.0;
	/** Chance per random tick, about once a minute, that an egg dies of cold. */
	private static final float CHILLS = 0.12F;

	private EntityType<?> bird = Wildlife.PARTRIDGE;
	private long hatches;

	public NestBlockEntity(final BlockPos pos, final BlockState state) {
		super(Wildlife.NEST_ENTITY, pos, state);
	}

	EntityType<?> bird() {
		return this.bird;
	}

	/** A quarter of a season from now. A new egg among the others starts them all again, so that they hatch together. */
	void laid(final ServerLevel level, final EntityType<?> kind) {
		this.bird = kind;
		this.hatches = level.getOverworldClockTime() + AshesConfig.get().daysPerSeason * SeasonTime.TICKS_PER_DAY / 4L;
		this.setChanged();
	}

	/** Public for the tests, which do not want to wait. */
	public void hurry() {
		this.hatches = 0L;
	}

	void brood(final ServerLevel level, final BlockState state) {
		WildAnimal mother = this.mother(level);
		int eggs = state.getValue(NestBlock.EGGS);
		if (mother == null && !this.isHeated(level)) {
			if (level.getRandom().nextFloat() < CHILLS) {
				level.setBlock(this.worldPosition, state.setValue(NestBlock.EGGS, eggs - 1), Block.UPDATE_ALL);
			}

			return;
		}

		if (level.getOverworldClockTime() < this.hatches) {
			return;
		}

		level.setBlock(this.worldPosition, state.setValue(NestBlock.EGGS, 0), Block.UPDATE_ALL);
		level.playSound(null, this.worldPosition, SoundEvents.TURTLE_EGG_HATCH, SoundSource.BLOCKS, 0.6F, 1.3F);
		for (int egg = 0; egg < eggs; egg++) {
			if (!(this.bird.create(level, EntitySpawnReason.BREEDING) instanceof AgeableMob young)) {
				return;
			}

			young.setBaby(true);
			young.snapTo(this.worldPosition.getX() + 0.3 + 0.4 * level.getRandom().nextFloat(), this.worldPosition.getY() + 0.2,
				this.worldPosition.getZ() + 0.3 + 0.4 * level.getRandom().nextFloat(), 360.0F * level.getRandom().nextFloat(), 0.0F);
			if (young instanceof WildAnimal wild) {
				wild.setMale(level.getRandom().nextBoolean());
				if (mother == null) {
					// Whoever it sees first is its mother.
					wild.befriend();
				} else {
					Wildlife.BORN.invoker().onBorn(mother, wild);
				}
			}

			level.addFreshEntity(young);
		}
	}

	/** The one that laid them. Another bird that lives here does not count. */
	private @Nullable WildAnimal mother(final ServerLevel level) {
		List<WildBird> mothers = level.getEntitiesOfClass(WildBird.class, new AABB(this.worldPosition).inflate(MOTHER_NEAR),
			each -> this.worldPosition.equals(each.nest()) && each.isAlive());
		return mothers.isEmpty() ? null : mothers.getFirst();
	}

	private boolean isHeated(final ServerLevel level) {
		for (BlockPos pos : BlockPos.withinManhattan(this.worldPosition, FIRE_REACHES)) {
			BlockState state = level.getBlockState(pos);
			if ((state.is(STRONG_HEAT) || state.is(WEAK_HEAT)) && state.getValueOrElse(BlockStateProperties.LIT, true)) {
				return true;
			}
		}

		return false;
	}

	@Override
	public void preRemoveSideEffects(final BlockPos pos, final BlockState state) {
		if (this.level != null) {
			for (int egg = 0; egg < state.getValue(NestBlock.EGGS); egg++) {
				Block.popResource(this.level, pos, Wildlife.eggOf(this.bird));
			}
		}
	}

	@Override
	protected void saveAdditional(final ValueOutput output) {
		super.saveAdditional(output);
		output.store("bird", BuiltInRegistries.ENTITY_TYPE.byNameCodec(), this.bird);
		output.putLong("hatches", this.hatches);
	}

	@Override
	protected void loadAdditional(final ValueInput input) {
		super.loadAdditional(input);
		this.bird = input.read("bird", BuiltInRegistries.ENTITY_TYPE.byNameCodec()).orElse(Wildlife.PARTRIDGE);
		this.hatches = input.getLongOr("hatches", 0L);
	}
}
