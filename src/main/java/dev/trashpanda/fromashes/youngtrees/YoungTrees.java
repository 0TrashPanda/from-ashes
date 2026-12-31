package dev.trashpanda.fromashes.youngtrees;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesModule;
import dev.trashpanda.fromashes.core.BlockNoises;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.registry.FlammableBlockRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.Vec3i;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Between the sapling and the tall tree: thin ones, which bend under a hand and fall to a sharp stone, and the poles they give. */
public final class YoungTrees implements AshesModule {
	public static final YoungTrunkBlock TRUNK = Ashes.block("young_trunk", YoungTrunkBlock::new,
		BlockBehaviour.Properties.of().strength(2.0F).sound(BlockSoundSets.WOOD).noOcclusion().randomTicks().ignitedByLava().pushReaction(PushReaction.POPPED));
	/** What was cut and lies there, until it is poles. */
	public static final FelledTrunkBlock FELLED = Ashes.block("felled_young_tree", FelledTrunkBlock::new,
		BlockBehaviour.Properties.of().strength(2.0F).sound(BlockSoundSets.WOOD).noOcclusion().ignitedByLava().pushReaction(PushReaction.POPPED));
	/** A thin trunk without its twigs. For walls, for a roof, and for whatever is built from sticks. */
	public static final PoleBlock POLES = Ashes.block("pole", PoleBlock::new,
		BlockBehaviour.Properties.of().strength(0.8F).sound(BlockSoundSets.WOOD).noOcclusion().ignitedByLava());
	public static final Item POLE = Ashes.item("pole", properties -> new BlockItem(POLES, properties), new Item.Properties().useBlockDescriptionPrefix());
	/** Long, straight and as thick as a finger. They bend, so they are as good for baskets as willow. */
	public static final Item HAZEL_RODS = Ashes.item("hazel_rods", Item::new, new Item.Properties().compostable(ContextIntProviders.COMPOSTABLE_LOW));

	/** A sapling became a young tree. */
	public static final Event<Sprouted> SPROUTED = EventFactory.createArrayBacked(Sprouted.class, listeners -> (level, foot, kind) -> {
		for (Sprouted listener : listeners) {
			listener.sprouted(level, foot, kind);
		}
	});

	private static final int QUIETLY = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
	/** How far the crown of a young tree reaches from its trunk. */
	private static final int CROWN = 2;
	/** The leaves of a tall tree next to it stay. */
	private static final int NEIGHBOURS = 4;
	/** Plants, loose rocks and snow. They cost a tree nothing. */
	private static final TagKey<Block> GIVES_WAY = Ashes.blockTag("gives_way_to_trees");
	private static final TagKey<Block> BENDS_ASIDE = Ashes.blockTag("bends_aside_for_trees");
	private static final Weight YOUNG = new Weight(Ashes.blockTag("crushed_by/young_trees"), Labour.HURTS);
	private static final ResourceKey<DamageType> STRUCK = Ashes.key(Registries.DAMAGE_TYPE, "falling_tree");
	/** One on its way to the ground. */
	public static final EntityType<FallingTree> FALLING = Registry.register(BuiltInRegistries.ENTITY_TYPE, Ashes.id("falling_young_tree"),
		EntityType.Builder.<FallingTree>of(FallingTree::new, MobCategory.MISC).noLootTable().noSummon().fireImmune().sized(0.5F, 0.5F).clientTrackingRange(6).updateInterval(20)
			.build(Ashes.key(Registries.ENTITY_TYPE, "falling_young_tree")));

	@FunctionalInterface
	public interface Sprouted {
		void sprouted(ServerLevel level, BlockPos foot, YoungTree kind);
	}

	/** Trees only grow on the server thread. */
	private static boolean growingUp;

	@Override
	public void initialize() {
		Registry.register(BuiltInRegistries.FEATURE_TYPE, Ashes.id("young_tree"), YoungTreeFeature.CODEC);
		BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(), GenerationStep.Decoration.VEGETAL_DECORATION, Ashes.key(Registries.PLACED_FEATURE, "young_trees"));
		AttackBlockCallback.EVENT.register(Chopping::hit);
		FlammableBlockRegistry.getDefaultInstance().add(TRUNK, 5, 20);
		FlammableBlockRegistry.getDefaultInstance().add(FELLED, 5, 20);
		FlammableBlockRegistry.getDefaultInstance().add(POLES, 5, 20);
	}

	/** A sapling is about to become a tree. If it is of a known kind, it becomes a young one first. */
	public static boolean comesFirst(final BlockState sapling) {
		return !growingUp && YoungTree.isSapling(sapling);
	}

	/** @return false where there is no room */
	public static boolean sprout(final ServerLevel level, final BlockPos pos, final BlockState sapling, final RandomSource random) {
		YoungTree kind = YoungTree.from(sapling, random);
		if (!place(level, pos, kind, random, true)) {
			return false;
		}

		SPROUTED.invoker().sprouted(level, pos, kind);
		return true;
	}

	/**
	 * Also used while the world is made, so it only looks at what is next to it.
	 *
	 * @param pos           of the lowest block, whatever is there now
	 * @param throughLeaves whether it finds its way up between the leaves of others
	 */
	public static boolean place(final LevelAccessor level, final BlockPos pos, final YoungTree kind, final RandomSource random, final boolean throughLeaves) {
		int wanted = random.nextIntBetweenInclusive(kind.shortest(), kind.tallest());
		int room = 0;
		while (room < wanted && isFree(level.getBlockState(pos.above(room + 1)), throughLeaves)) {
			room++;
		}

		if (room < kind.shortest()) {
			return false;
		}

		for (int y = 0; y < room; y++) {
			Part part = y == 0 ? Part.FOOT : y == room - 1 ? Part.TOP : Part.STEM;
			level.setBlock(pos.above(y), TRUNK.defaultBlockState().setValue(YoungTrunkBlock.KIND, kind).setValue(YoungTrunkBlock.PART, part), Block.UPDATE_ALL);
		}

		BlockPos top = pos.above(room - 1);
		for (Vec3i leaf : kind.crown().leaves(room, random)) {
			BlockPos at = top.offset(leaf);
			if (at.getY() >= pos.getY() && isFree(level.getBlockState(at), false)) {
				int steps = Math.abs(leaf.getX()) + Math.abs(leaf.getZ()) + Math.max(0, leaf.getY());
				level.setBlock(at, kind.leaves().defaultBlockState().setValue(LeavesBlock.DISTANCE, steps), Block.UPDATE_ALL);
			}
		}

		return true;
	}

	private static boolean isFree(final BlockState state, final boolean throughLeaves) {
		return state.isAir() || state.canBeReplaced() && state.getFluidState().isEmpty() || throughLeaves && state.is(BlockTags.LEAVES);
	}

	/** The lowest block of the tree that this is a part of. */
	static BlockPos foot(final LevelReader level, final BlockPos pos) {
		YoungTree kind = level.getBlockState(pos).getValue(YoungTrunkBlock.KIND);
		BlockPos foot = pos;
		while (!YoungTrunkBlock.standsOnGround(level.getBlockState(foot)) && YoungTrunkBlock.is(level.getBlockState(foot.below()), kind)) {
			foot = foot.below();
		}

		return foot;
	}

	/** From its foot to its top. */
	static List<BlockPos> trunk(final LevelReader level, final BlockPos foot, final YoungTree kind) {
		List<BlockPos> trunk = new ArrayList<>();
		BlockPos pos = foot;
		while (YoungTrunkBlock.is(level.getBlockState(pos), kind) && (trunk.isEmpty() || !YoungTrunkBlock.standsOnGround(level.getBlockState(pos)))) {
			trunk.add(pos);
			pos = pos.above();
		}

		return trunk;
	}

	static boolean isStump(final BlockState state) {
		return state.is(TRUNK) && state.getValue(YoungTrunkBlock.PART) == Part.STUMP;
	}

	/** The leaves that only this trunk holds. */
	private static Set<BlockPos> crown(final LevelReader level, final List<BlockPos> trunk, final YoungTree kind) {
		Set<BlockPos> crown = new HashSet<>();
		List<BlockPos> others = new ArrayList<>();
		for (BlockPos pos : BlockPos.betweenClosed(trunk.getFirst().offset(-NEIGHBOURS, -NEIGHBOURS, -NEIGHBOURS), trunk.getLast().offset(NEIGHBOURS, NEIGHBOURS, NEIGHBOURS))) {
			BlockState other = level.getBlockState(pos);
			if (other.is(BlockTags.PREVENTS_NEARBY_LEAF_DECAY) && !isStump(other) && !trunk.contains(pos)) {
				others.add(pos.immutable());
			}
		}

		List<BlockPos> last = trunk;
		for (int step = 1; step <= CROWN; step++) {
			int away = step;
			List<BlockPos> next = new ArrayList<>();
			for (BlockPos from : last) {
				for (Direction side : Direction.values()) {
					BlockPos pos = from.relative(side);
					BlockState state = level.getBlockState(pos);
					if (state.is(kind.leaves()) && !state.getValue(LeavesBlock.PERSISTENT) && others.stream().noneMatch(other -> other.distManhattan(pos) <= away) && crown.add(pos)) {
						next.add(pos);
					}
				}
			}

			last = next;
		}

		return crown;
	}

	/** A push by hand. All but the foot gives way, and springs back. */
	static void bend(final ServerLevel level, final List<BlockPos> trunk, final YoungTree kind, final Direction to) {
		Strain pushed = Strain.pushed(to);
		for (BlockPos pos : trunk.subList(1, trunk.size())) {
			level.setBlock(pos, level.getBlockState(pos).setValue(YoungTrunkBlock.STRAIN, pushed), QUIETLY);
			level.scheduleTick(pos, TRUNK, pushed.lasts());
		}

		BlockPos top = trunk.getLast().above();
		BlockState leaves = kind.leaves().defaultBlockState();
		BlockNoises.hit(level, top, leaves, 0.8F, 0.9F + 0.2F * level.getRandom().nextFloat());
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, leaves), top.getX() + 0.5, top.getY(), top.getZ() + 0.5, 6, 0.6, 0.3, 0.6, 0.02);
	}

	/** The foot is cut through. The whole tree comes down, away from who cut it, and a torn stump stays. Fruit and seeds shake loose. */
	static void topple(final ServerLevel level, final List<BlockPos> trunk, final YoungTree kind, final Direction away) {
		BlockPos foot = trunk.getFirst();
		int length = trunk.size();
		Map<BlockPos, BlockState> crown = new HashMap<>();
		crown(level, trunk, kind).forEach(leaf -> crown.put(leaf, level.getBlockState(leaf)));
		crown.forEach((leaf, state) -> {
			// The sticks are still on it, and come off with the branches.
			Block.getDrops(state, level, leaf, null, null, ItemStack.EMPTY).stream().filter(stack -> !stack.is(Items.STICK)).forEach(stack -> Block.popResource(level, leaf, stack));
			level.setBlock(leaf, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
		});
		for (BlockPos pos : trunk.subList(1, length).reversed()) {
			level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
		}

		level.setBlock(foot, TRUNK.defaultBlockState().setValue(YoungTrunkBlock.KIND, kind).setValue(YoungTrunkBlock.PART, Part.STUMP), Block.UPDATE_ALL);
		// Only now that its own leaves are not in the way.
		Fall fall = Fall.find(away, length, length, new Around(level, foot, YOUNG));
		level.playSound(null, foot, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, SoundSource.BLOCKS, 0.4F, 1.5F);
		level.addFreshEntity(new FallingTree(level, foot, kind, length, fall, crown));
	}

	static BlockState lying(final YoungTree kind, final int piece, final int length) {
		Part part = piece == length - 1 ? Part.TOP : piece == 0 ? Part.FOOT : Part.STEM;
		return FELLED.defaultBlockState().setValue(FelledTrunkBlock.KIND, kind).setValue(FelledTrunkBlock.PART, part);
	}

	/** It reaches the ground, or whatever stops it. Only now it breaks things, because the world went on meanwhile. */
	static void land(final ServerLevel level, final BlockPos foot, final YoungTree kind, final int length, final Direction to) {
		Fall fall = Fall.along(to, length, length, new Around(level, foot, YOUNG));
		for (Fall.Cell cell : fall.breaks()) {
			level.destroyBlock(foot.relative(to, cell.out()).above(cell.up()), true);
		}

		BlockPos last = foot;
		Set<LivingEntity> struck = new HashSet<>();
		for (int i = 0; i < length; i++) {
			int rest = fall.rests().get(i);
			BlockState lying = lying(kind, i, length).setValue(FelledTrunkBlock.FACING, to);
			if (rest == Fall.OFF) {
				// It breaks off, and what it is made of falls down before what stopped it.
				BlockPos before = last;
				FelledTrunkBlock.gives(lying, level.getRandom()).forEach(stack -> Block.popResource(level, before, stack));
				continue;
			}

			last = foot.relative(to, i + 1).above(rest);
			struck.addAll(level.getEntitiesOfClass(LivingEntity.class, new AABB(last)));
			BlockState there = level.getBlockState(last);
			if (!there.isAir() && !there.is(Blocks.SNOW)) {
				level.destroyBlock(last, true);
			}

			level.setBlock(last, lying, Block.UPDATE_ALL);
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, kind.leaves().defaultBlockState()), last.getX() + 0.5, last.getY() + 0.4, last.getZ() + 0.5, 14, 0.5, 0.25, 0.5, 0.05);
		}

		struck.forEach(entity -> entity.hurtServer(level, level.damageSources().source(STRUCK), YOUNG.hurts));
		BlockPos middle = foot.relative(to, (length + 1) / 2);
		BlockNoises.place(level, middle, kind.leaves(), 1.0F, 0.6F);
		BlockNoises.place(level, middle, kind.log(), 0.8F, 0.7F);
	}

	/**
	 * How hard a tree comes down. Heavier ones can break more, by a tag of their own.
	 *
	 * @param hurts somebody who stands in the way, in half hearts
	 */
	private record Weight(TagKey<Block> crushes, float hurts) {
	}

	/** What stands around the foot, for a tree of this weight. */
	private record Around(ServerLevel level, BlockPos foot, Weight weight) implements Fall.Ground {
		private BlockPos pos(final Direction to, final int out, final int up) {
			return this.foot.relative(to, out).above(up);
		}

		private Fall.Thing at(final BlockPos pos) {
			if (!this.level.isLoaded(pos)) {
				return Fall.Thing.STRONG;
			}

			BlockState state = this.level.getBlockState(pos);
			if (!state.getFluidState().isEmpty()) {
				return Fall.Thing.STRONG;
			}

			return state.canBeReplaced() || state.is(GIVES_WAY) ? Fall.Thing.FREE : state.is(BENDS_ASIDE) ? Fall.Thing.BENDS : state.is(this.weight.crushes) ? Fall.Thing.WEAK : Fall.Thing.STRONG;
		}

		@Override
		public Fall.Thing at(final Direction to, final int out, final int up) {
			return this.at(this.pos(to, out, up));
		}

		/** Wood floats as well. */
		@Override
		public boolean carries(final Direction to, final int out, final int up) {
			BlockPos pos = this.pos(to, out, up);
			BlockState ground = this.level.getBlockState(pos);
			return ground.isFaceSturdy(this.level, pos, Direction.UP) || ground.getFluidState().is(FluidTags.WATER);
		}

		@Override
		public boolean goesOn(final Direction to, final int out, final int up) {
			BlockPos pos = this.pos(to, out, up);
			return Direction.Plane.HORIZONTAL.stream().map(pos::relative).anyMatch(beside -> !this.level.getBlockState(beside).getCollisionShape(this.level, beside).isEmpty()
				&& this.at(beside).compareTo(Fall.Thing.WEAK) >= 0);
		}
	}

	/** Without anybody at work: what stands on a trunk that is gone comes down with it, and lies where it was. */
	static void fell(final ServerLevel level, final BlockPos from, final YoungTree kind, final boolean drops, final BlockPos lies) {
		List<BlockPos> trunk = trunk(level, from, kind);
		if (trunk.isEmpty() || YoungTrunkBlock.standsOnGround(level.getBlockState(from))) {
			return;
		}

		strip(level, trunk, kind, drops);
		for (BlockPos pos : trunk.reversed()) {
			BlockState state = level.getBlockState(pos);
			level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, pos, Block.getId(state));
			level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
			if (drops) {
				YoungTrunkBlock.gives(state, level.getRandom()).forEach(stack -> Block.popResource(level, lies, stack));
			}
		}
	}

	/** Takes the crown away. */
	static void strip(final ServerLevel level, final List<BlockPos> trunk, final YoungTree kind, final boolean drops) {
		for (BlockPos leaf : crown(level, trunk, kind)) {
			BlockState state = level.getBlockState(leaf);
			if (drops) {
				Block.dropResources(state, level, leaf);
			}

			level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, leaf, Block.getId(state));
			level.setBlock(leaf, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
		}
	}

	/** The young tree makes way for the tall one. Where that has no room, it stays as it is. */
	public static boolean growUp(final ServerLevel level, final BlockPos foot, final RandomSource random) {
		YoungTree kind = level.getBlockState(foot).getValue(YoungTrunkBlock.KIND);
		Map<BlockPos, BlockState> before = new HashMap<>();
		// Four of a kind in a square grow into one great tree, as saplings do.
		List<BlockPos> feet = square(level, foot, kind);
		for (BlockPos pos : feet) {
			List<BlockPos> trunk = trunk(level, pos, kind);
			List<BlockPos> all = new ArrayList<>(crown(level, trunk, kind));
			all.addAll(trunk.reversed());
			for (BlockPos part : all) {
				before.putIfAbsent(part, level.getBlockState(part));
				level.setBlock(part, Blocks.AIR.defaultBlockState(), QUIETLY);
			}
		}

		boolean grown = false;
		growingUp = true;
		try {
			String feature = kind.grownUp();
			if (feature != null) {
				grown = level.registryAccess().lookupOrThrow(Registries.FEATURE).getOrThrow(ResourceKey.create(Registries.FEATURE, Identifier.withDefaultNamespace(feature))).value()
					.place(level, level.getChunkSource().getGenerator(), random, foot);
			} else if (kind.sapling() instanceof SaplingBlock sapling) {
				BlockState ready = ready(sapling.defaultBlockState());
				feet.forEach(pos -> level.setBlock(pos, ready, QUIETLY));
				sapling.advanceTree(level, foot, ready, random);
				grown = !level.getBlockState(foot).is(sapling);
			}
		} finally {
			growingUp = false;
		}

		if (!grown) {
			before.entrySet().stream().sorted(Comparator.comparingInt(entry -> entry.getKey().getY())).forEach(entry -> level.setBlock(entry.getKey(), entry.getValue(), QUIETLY));
		}

		return grown;
	}

	/** The feet of four young trees that stand in a square, or only this one. */
	private static List<BlockPos> square(final ServerLevel level, final BlockPos foot, final YoungTree kind) {
		for (int x = -1; x <= 0; x++) {
			for (int z = -1; z <= 0; z++) {
				BlockPos corner = foot.offset(x, 0, z);
				List<BlockPos> feet = List.of(corner, corner.east(), corner.south(), corner.east().south());
				if (feet.stream().allMatch(pos -> YoungTrunkBlock.is(level.getBlockState(pos), kind) && level.getBlockState(pos).getValue(YoungTrunkBlock.PART) == Part.FOOT)) {
					return feet;
				}
			}
		}

		return List.of(foot);
	}

	/** A sapling has its own count of steps, and this one has done them all. */
	private static BlockState ready(final BlockState sapling) {
		BlockState ready = sapling;
		for (Property<?> property : sapling.getProperties()) {
			if (property instanceof IntegerProperty steps) {
				ready = ready.setValue(steps, Collections.max(steps.getPossibleValues()));
			}
		}

		return ready;
	}
}
