package dev.trashpanda.fromashes.youngtrees;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesModule;
import dev.trashpanda.fromashes.core.BlockNoises;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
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
import net.minecraft.util.Mth;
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
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;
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
	/** What was cut and leans on something, or broke over it. */
	public static final LeaningTreeBlock LEANING = Ashes.block("leaning_young_tree", LeaningTreeBlock::new,
		BlockBehaviour.Properties.of().strength(2.0F).sound(BlockSoundSets.WOOD).noOcclusion().dynamicShape().ignitedByLava().pushReaction(PushReaction.POPPED));
	static final BlockEntityType<LeaningTreeBlockEntity> LEANING_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, Ashes.id("leaning_young_tree"),
		FabricBlockEntityTypeBuilder.create(LeaningTreeBlockEntity::new, LEANING).build());
	/** A thin trunk without its twigs. For walls, for a roof, and for whatever is built from sticks. */
	public static final PoleBlock POLES = Ashes.block("pole", PoleBlock::new,
		BlockBehaviour.Properties.of().strength(0.8F).sound(BlockSoundSets.WOOD).noOcclusion().ignitedByLava());
	public static final Item POLE = Ashes.item("pole", properties -> new BlockItem(POLES, properties), new Item.Properties().useBlockDescriptionPrefix());
	/** Long, straight and as thick as a finger. They bend, so they are as good for baskets as willow. */
	public static final Item HAZEL_RODS = Ashes.item("hazel_rods", Item::new, new Item.Properties().compostable(ContextIntProviders.COMPOSTABLE_LOW));

	/** Small, dry and pale. They catch fire and make a soft bed, and they are far too small for anything that needs a sheet of bark. */
	public static final Item WOOD_CHIPS = Ashes.item("wood_chips", Item::new, new Item.Properties().compostable(ContextIntProviders.COMPOSTABLE_LOW));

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
	/** Of a trunk, to see what it touches. */
	private static final double HALF_WIDE = 2.5 / 16.0;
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
		FallingTree.register();
		AttackBlockCallback.EVENT.register(Chopping::hit);
		FlammableBlockRegistry.getDefaultInstance().add(TRUNK, 5, 20);
		FlammableBlockRegistry.getDefaultInstance().add(FELLED, 5, 20);
		FlammableBlockRegistry.getDefaultInstance().add(LEANING, 5, 20);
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

	/** Cuts through a young tree at once. */
	public static void topple(final ServerLevel level, final BlockPos foot, final Direction away) {
		YoungTree kind = level.getBlockState(foot).getValue(YoungTrunkBlock.KIND);
		topple(level, trunk(level, foot, kind), kind, away);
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

		level.setBlock(foot, TRUNK.defaultBlockState().setValue(YoungTrunkBlock.KIND, kind).setValue(YoungTrunkBlock.PART, Part.STUMP).setValue(YoungTrunkBlock.STRAIN, Strain.THIN), Block.UPDATE_ALL);
		List<Piece> pieces = Piece.tree(length);
		// Only now that its own leaves are not in the way.
		Fall fall = Fall.find(away, pieces, around(level, foot, Set.of()));
		level.playSound(null, foot, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, SoundSource.BLOCKS, 0.4F, 1.5F);
		level.addFreshEntity(new FallingTree(level, new LeaningTree(kind, fall.to(), foot.immutable(), 0, pieces, Pose.STANDS), fall, crown));
	}

	/** A tree that lay already lost what held it, or a part of itself. It comes to rest anew. */
	static void settle(final ServerLevel level, final LeaningTree tree) {
		Fall fall = fall(level, tree);
		if (fall == null) {
			comesApart(level, tree);
		} else {
			level.addFreshEntity(new FallingTree(level, tree, fall, Map.of()));
		}
	}

	private static @Nullable Fall fall(final ServerLevel level, final LeaningTree tree) {
		Fall.Ground ground = around(level, tree.foot(), Set.of());
		if (tree.pose().equals(Pose.STANDS)) {
			return Fall.along(tree.to(), tree.pieces(), tree.pose(), tree.pieces().size(), ground);
		}

		// One that only settles breaks nothing. From higher up it does.
		Fall gently = Fall.along(tree.to(), tree.pieces(), tree.pose(), 0, ground);
		int deep = gently == null ? 0 : (int) (tree.pose().y() - gently.rests().y());
		return deep > 0 ? Fall.along(tree.to(), tree.pieces(), tree.pose(), Math.min(deep, tree.pieces().size()), ground) : gently;
	}

	/** There is no place for it at all. */
	private static void comesApart(final ServerLevel level, final LeaningTree tree) {
		for (int i = 0; i < tree.pieces().size(); i++) {
			FelledTrunkBlock.gives(tree.flat(i), level.getRandom()).forEach(stack -> Block.popResource(level, tree.foot(), stack));
		}
	}

	/** It reaches the ground, or whatever stops it, and breaks what is weak. Null: it came apart. */
	static @Nullable Fall strike(final ServerLevel level, final LeaningTree tree) {
		Fall fall = fall(level, tree);
		if (fall == null) {
			comesApart(level, tree);
			return null;
		}

		for (Fall.Cell cell : fall.breaks()) {
			level.destroyBlock(tree.foot().relative(tree.to(), cell.out()).above(cell.up()), true);
		}

		LeaningTree rests = tree.posed(fall.rests());
		YoungTree kind = tree.kind();
		boolean hard = tree.pose().equals(Pose.STANDS) || tree.pose().y() - fall.rests().y() >= 1.0F;
		Set<LivingEntity> struck = new HashSet<>();
		for (BlockPos pos : rests.cells().keySet()) {
			struck.addAll(level.getEntitiesOfClass(LivingEntity.class, new AABB(pos)));
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, kind.leaves().defaultBlockState()), pos.getX() + 0.5, pos.getY() + 0.4, pos.getZ() + 0.5, hard ? 14 : 3, 0.5, 0.25, 0.5, 0.05);
		}

		if (hard) {
			struck.forEach(entity -> entity.hurtServer(level, level.damageSources().source(STRUCK), YOUNG.hurts));
		}

		BlockPos middle = rests.row((tree.pieces().size() - 1) / 2);
		BlockNoises.place(level, middle, kind.leaves(), hard ? 1.0F : 0.5F, 0.6F);
		BlockNoises.place(level, middle, kind.log(), hard ? 0.8F : 0.4F, 0.7F);
		if (fall.rests().isCracked() && !tree.pose().isCracked()) {
			double out = fall.rests().x(fall.rests().crack(), 0.1) - 0.5;
			double x = tree.foot().getX() + 0.5 + out * tree.to().getStepX();
			double y = tree.foot().getY() + fall.rests().y(fall.rests().crack(), 0.1);
			double z = tree.foot().getZ() + 0.5 + out * tree.to().getStepZ();
			level.playSound(null, x, y, z, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, SoundSource.BLOCKS, 0.5F, 1.1F);
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, POLES.defaultBlockState()), x, y, z, 12, 0.1, 0.1, 0.1, 0.08);
		}

		return fall;
	}

	/** It rests. On flat ground it is one block for each piece, and everywhere else it leans. */
	static void lie(final ServerLevel level, final LeaningTree tree) {
		Pose pose = tree.pose();
		int first = Math.round(pose.x());
		int up = Math.round(pose.y());
		List<BlockPos> row = new ArrayList<>();
		if (!pose.isCracked() && pose.angle() == 0.0F && Math.abs(pose.y() - up) < 0.02F) {
			for (int i = 0; i < tree.pieces().size(); i++) {
				row.add(tree.foot().relative(tree.to(), first + i).above(up));
			}
		}

		if (row.isEmpty() || !row.stream().allMatch(pos -> isFreeFor(level, pos)) || !isCarried(level, tree.to(), tree.pieces(), row)) {
			LeaningTreeBlock.place(level, tree);
			return;
		}

		for (int i = 0; i < row.size(); i++) {
			clear(level, row.get(i));
			level.setBlock(row.get(i), tree.flat(i), Block.UPDATE_ALL);
		}
	}

	private static boolean isCarried(final ServerLevel level, final Direction to, final List<Piece> pieces, final List<BlockPos> row) {
		Around ground = new Around(level, row.getFirst(), YOUNG, Set.of(), new HashMap<>());
		boolean[] carried = new boolean[row.size()];
		for (int i = 0; i < carried.length; i++) {
			carried[i] = ground.carries(to, i, -1);
		}

		return Fall.holds(pieces, carried);
	}

	/** Something beside a tree on flat ground changed. If nothing holds it now, it comes down as one. */
	static void check(final ServerLevel level, final BlockPos pos, final BlockState state) {
		Direction to = state.getValue(FelledTrunkBlock.FACING);
		BlockPos from = pos;
		while (FelledTrunkBlock.goesOn(level, from, level.getBlockState(from), false)) {
			from = from.relative(to.getOpposite());
		}

		List<BlockPos> row = new ArrayList<>(List.of(from));
		while (FelledTrunkBlock.goesOn(level, row.getLast(), level.getBlockState(row.getLast()), true)) {
			row.add(row.getLast().relative(to));
		}

		List<Piece> pieces = row.stream().map(level::getBlockState).map(piece -> new Piece(piece.getValue(FelledTrunkBlock.PART), piece.getValue(FelledTrunkBlock.TRIM))).toList();
		if (isCarried(level, to, pieces, row)) {
			return;
		}

		row.forEach(piece -> level.setBlock(piece, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL));
		settle(level, new LeaningTree(state.getValue(FelledTrunkBlock.KIND), to, from.relative(to.getOpposite()), 0, pieces, new Pose(1.0F, 0.0F, 0.0F, Pose.WHOLE, 0.0F)));
	}

	/** Whether a felled tree can lie there, on what grows there now. */
	static boolean isFreeFor(final ServerLevel level, final BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		return state.getFluidState().isEmpty() && (state.canBeReplaced() || state.is(GIVES_WAY));
	}

	static void clear(final ServerLevel level, final BlockPos pos) {
		BlockState there = level.getBlockState(pos);
		if (!there.isAir() && !there.is(Blocks.SNOW)) {
			level.destroyBlock(pos, true);
		}
	}

	/** @param own blocks of the tree itself, which do not hold it */
	static Fall.Ground around(final ServerLevel level, final BlockPos foot, final Set<BlockPos> own) {
		return new Around(level, foot, YOUNG, own, new HashMap<>());
	}

	/**
	 * How hard a tree comes down. Heavier ones can break more, by a tag of their own.
	 *
	 * @param hurts somebody who stands in the way, in half hearts
	 */
	private record Weight(TagKey<Block> crushes, float hurts) {
	}

	/** What stands around the foot, for a tree of this weight. */
	private record Around(ServerLevel level, BlockPos foot, Weight weight, Set<BlockPos> own, Map<BlockPos, VoxelShape> shapes) implements Fall.Ground {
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

			if (this.own.contains(pos) || state.canBeReplaced() || state.is(GIVES_WAY)) {
				return Fall.Thing.FREE;
			}

			if (state.is(BENDS_ASIDE)) {
				return Fall.Thing.BENDS;
			}

			// A bush or a sign holds nothing up.
			if (state.getCollisionShape(this.level, pos).isEmpty() && state.getDestroySpeed(this.level, pos) >= 0.0F) {
				return Fall.Thing.LOOSE;
			}

			return state.is(this.weight.crushes) ? Fall.Thing.WEAK : Fall.Thing.STRONG;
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

		/** Only the strip in the middle counts, as wide as a trunk. What has no body of its own, such as water or a sign, fills its whole block. */
		@Override
		public boolean fills(final Direction to, final double x, final double y) {
			BlockPos pos = this.pos(to, Mth.floor(x), Mth.floor(y));
			VoxelShape shape = this.shapes.computeIfAbsent(pos, at -> this.level.isLoaded(at) ? this.level.getBlockState(at).getCollisionShape(this.level, at) : Shapes.block());
			if (shape.isEmpty()) {
				return true;
			}

			double out = to.getAxisDirection() == Direction.AxisDirection.POSITIVE ? Mth.frac(x) : 1.0 - Mth.frac(x);
			double up = Mth.frac(y);
			boolean alongX = to.getAxis() == Direction.Axis.X;
			for (AABB box : shape.toAabbs()) {
				if (out >= (alongX ? box.minX : box.minZ) && out <= (alongX ? box.maxX : box.maxZ) && up >= box.minY && up <= box.maxY
					&& 0.5 + HALF_WIDE > (alongX ? box.minZ : box.minX) && 0.5 - HALF_WIDE < (alongX ? box.maxZ : box.maxX)) {
					return true;
				}
			}

			return false;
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
