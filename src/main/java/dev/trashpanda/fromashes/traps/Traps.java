package dev.trashpanda.fromashes.traps;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesModule;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerBlockEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;

/** Snares for small animals, covered pits for big ones, and food that brings them there. */
public final class Traps implements AshesModule {
	public static final SnareBlock SNARE = Ashes.block("snare", SnareBlock::new,
		BlockBehaviour.Properties.of().noCollision().noOcclusion().strength(0.3F).sound(BlockSoundSets.WOOD).pushReaction(PushReaction.POPPED));
	public static final PitCoverBlock PIT_COVER = Ashes.block("pit_cover", PitCoverBlock::new,
		BlockBehaviour.Properties.of().noOcclusion().strength(0.3F).sound(BlockSoundSets.GRASS).pushReaction(PushReaction.POPPED));
	public static final StakesBlock STAKES = Ashes.block("stakes", StakesBlock::new,
		BlockBehaviour.Properties.of().noOcclusion().strength(0.8F).sound(BlockSoundSets.WOOD).pushReaction(PushReaction.POPPED));
	public static final BlockEntityType<TrapBlockEntity> BLOCK_ENTITY = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE, Ashes.id("trap"), FabricBlockEntityTypeBuilder.create(TrapBlockEntity::new, SNARE, PIT_COVER).build()
	);

	public static final TagKey<Item> BAIT = Ashes.itemTag("bait");
	/** Small enough for a loop of cord. */
	static final TagKey<EntityType<?>> SNARED = TagKey.create(Registries.ENTITY_TYPE, Ashes.id("snared"));
	/** The same for those that are only small enough while they are young. */
	private static final TagKey<EntityType<?>> SNARED_YOUNG = TagKey.create(Registries.ENTITY_TYPE, Ashes.id("snared_young"));
	/** Sometimes bites or tears itself free. */
	static final TagKey<EntityType<?>> BREAKS_SNARES = TagKey.create(Registries.ENTITY_TYPE, Ashes.id("breaks_snares"));
	static final ResourceKey<DamageType> SNARE_DAMAGE = Ashes.key(Registries.DAMAGE_TYPE, "snare");
	static final ResourceKey<DamageType> STAKES_DAMAGE = Ashes.key(Registries.DAMAGE_TYPE, "stakes");

	private static final Set<TrapBlockEntity> LOADED = new HashSet<>();

	@Override
	public void initialize() {
		item("snare", SNARE);
		item("pit_cover", PIT_COVER);
		item("stakes", STAKES);
		ServerBlockEntityEvents.BLOCK_ENTITY_LOAD.register((entity, level) -> {
			if (entity instanceof TrapBlockEntity trap) {
				LOADED.add(trap);
			}
		});
		ServerBlockEntityEvents.BLOCK_ENTITY_UNLOAD.register((entity, level) -> LOADED.remove(entity));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> LOADED.clear());
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (entity instanceof Animal animal && animal.getGoalSelector().getAvailableGoals().stream().map(WrappedGoal::getGoal).noneMatch(BaitGoal.class::isInstance)) {
				animal.getGoalSelector().addGoal(3, new BaitGoal(animal));
			}
		});
	}

	static boolean fitsSnare(final LivingEntity animal) {
		return animal.is(SNARED) || animal.isBaby() && animal.is(SNARED_YOUNG);
	}

	/** The nearest food laid out on a trap that this animal likes. */
	static @Nullable TrapBlockEntity nearestBait(final Animal animal, final double range) {
		return LOADED.stream()
			.filter(trap -> trap.getLevel() == animal.level() && !trap.isRemoved() && trap.isArmed() && animal.isFood(trap.bait())
				&& trap.getBlockPos().closerToCenterThan(animal.position(), range))
			.min(Comparator.comparingDouble(trap -> trap.getBlockPos().distToCenterSqr(animal.position()))).orElse(null);
	}

	private static void item(final String name, final Block block) {
		Ashes.item(name, properties -> new BlockItem(block, properties), new Item.Properties().useBlockDescriptionPrefix());
	}
}
