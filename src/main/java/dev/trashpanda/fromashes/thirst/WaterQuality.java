package dev.trashpanda.fromashes.thirst;

import com.mojang.serialization.Codec;
import dev.trashpanda.fromashes.core.Ashes;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.tags.TagKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.material.FluidState;

import java.util.Locale;
import java.util.function.BiPredicate;

public enum WaterQuality implements StringRepresentable {
	/** Boiled. */
	CLEAN,
	/** From a river or anything else that flows. Fine to drink. */
	FRESH,
	/** From a pond or a swamp. It may make you ill. */
	STILL,
	/** Makes you thirstier. */
	SALT,
	/** Not water yet. */
	SNOW;

	public static final TagKey<Biome> SALT_WATER = TagKey.create(Registries.BIOME, Ashes.id("salt_water"));
	public static final TagKey<Biome> RUNNING_WATER = TagKey.create(Registries.BIOME, Ashes.id("running_water"));
	public static final Codec<WaterQuality> CODEC = StringRepresentable.fromEnum(WaterQuality::values);
	public static final StreamCodec<ByteBuf, WaterQuality> STREAM_CODEC =
		ByteBufCodecs.VAR_INT.map(id -> values()[Math.floorMod(id, values().length)], WaterQuality::ordinal);

	/** Says where water is part of a river, whatever grows around it. */
	private static BiPredicate<Level, BlockPos> runs = (level, pos) -> false;

	public static void runs(final BiPredicate<Level, BlockPos> rivers) {
		runs = rivers;
	}

	/** The water at a place in the world. */
	public static WaterQuality at(final Level level, final BlockPos pos, final FluidState water) {
		var biome = level.getBiome(pos);
		if (biome.is(SALT_WATER)) {
			return SALT;
		}

		return !water.isSource() || biome.is(RUNNING_WATER) || runs.test(level, pos) ? FRESH : STILL;
	}

	/** Water is as bad as the worst that went into it. */
	public WaterQuality mixedWith(final WaterQuality other) {
		return this.compareTo(other) > 0 ? this : other;
	}

	public boolean drinkable() {
		return this != SNOW;
	}

	/** Fire kills what lives in it and melts snow, but the salt stays behind. */
	public boolean improvesByBoiling() {
		return this == FRESH || this == STILL || this == SNOW;
	}

	@Override
	public String getSerializedName() {
		return this.name().toLowerCase(Locale.ROOT);
	}
}
