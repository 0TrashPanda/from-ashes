package dev.trashpanda.fromashes.refining;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import dev.trashpanda.fromashes.geology.GeologyBlocks;
import dev.trashpanda.fromashes.geology.Mineral;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.ValidationContext;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

import java.util.Locale;

/** In a loot table: this dust was a piece of a mineral until just now. It changes nothing about the item, but you see and hear the piece break. */
public record Shattered(Mineral mineral) implements LootItemFunction {
	static final MapCodec<Shattered> CODEC = Codec.STRING.fieldOf("mineral")
		.xmap(name -> new Shattered(Mineral.valueOf(name.toUpperCase(Locale.ROOT))), shattered -> shattered.mineral.name().toLowerCase(Locale.ROOT));

	@Override
	public MapCodec<Shattered> codec() {
		return CODEC;
	}

	@Override
	public void validate(final ValidationContext context) {
	}

	@Override
	public ItemStack apply(final ItemStack stack, final LootContext context) {
		Vec3 origin = context.getOptional(LootContextParams.ORIGIN);
		if (origin != null) {
			show(context.getLevel(), origin, this.mineral);
		}

		return stack;
	}

	public static void show(final ServerLevel level, final Vec3 at, final Mineral mineral) {
		Item chunk = GeologyBlocks.chunk(mineral);
		level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, chunk == null ? Refining.clean(mineral) : chunk), at.x, at.y, at.z, 14, 0.2, 0.2, 0.2, 0.08);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.TURTLE_EGG_CRACK, SoundSource.BLOCKS, 0.7F, 1.2F + 0.3F * level.getRandom().nextFloat());
	}
}
