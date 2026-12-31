package dev.trashpanda.fromashes.youngtrees;

import dev.trashpanda.fromashes.harvest.Harvesting;
import dev.trashpanda.fromashes.plants.ForestTree;
import dev.trashpanda.fromashes.plants.FruitTree;
import dev.trashpanda.fromashes.plants.Plants;
import dev.trashpanda.fromashes.woods.Woods;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Every kind of tree that is young before it is tall. A new kind of tree is one line here: its bark, its leaves, what it grows from,
 * how many blocks of trunk it has while it is young, and how it carries its first leaves. Everything else follows.
 */
public enum YoungTree implements StringRepresentable {
	OAK(Blocks.OAK_LOG, Blocks.OAK_LEAVES, Blocks.OAK_SAPLING, 2, 4, Crown.ROUND),
	BIRCH(Blocks.BIRCH_LOG, Blocks.BIRCH_LEAVES, Blocks.BIRCH_SAPLING, 3, 4, Crown.SLIM),
	SPRUCE(Blocks.SPRUCE_LOG, Blocks.SPRUCE_LEAVES, Blocks.SPRUCE_SAPLING, 2, 4, Crown.CONE),
	JUNGLE(Blocks.JUNGLE_LOG, Blocks.JUNGLE_LEAVES, Blocks.JUNGLE_SAPLING, 3, 4, Crown.ROUND),
	ACACIA(Blocks.ACACIA_LOG, Blocks.ACACIA_LEAVES, Blocks.ACACIA_SAPLING, 2, 3, Crown.ROUND),
	CHERRY(Blocks.CHERRY_LOG, Blocks.CHERRY_LEAVES, Blocks.CHERRY_SAPLING, 2, 3, Crown.ROUND),
	DARK_OAK(Blocks.DARK_OAK_LOG, Blocks.DARK_OAK_LEAVES, Blocks.DARK_OAK_SAPLING, 2, 3, Crown.ROUND),
	PALE_OAK(Blocks.PALE_OAK_LOG, Blocks.PALE_OAK_LEAVES, Blocks.PALE_OAK_SAPLING, 2, 3, Crown.ROUND),
	MANGROVE(Blocks.MANGROVE_LOG, Blocks.MANGROVE_LEAVES, Blocks.MANGROVE_PROPAGULE, 2, 3, Crown.ROUND),
	RED_POPLAR(Blocks.POPLAR_LOG, Blocks.RED_POPLAR_LEAVES, Blocks.POPLAR_SAPLING, 3, 4, Crown.SLIM),
	ORANGE_POPLAR(Blocks.POPLAR_LOG, Blocks.ORANGE_POPLAR_LEAVES, Blocks.POPLAR_SAPLING, 3, 4, Crown.SLIM),
	YELLOW_POPLAR(Blocks.POPLAR_LOG, Blocks.YELLOW_POPLAR_LEAVES, Blocks.POPLAR_SAPLING, 3, 4, Crown.SLIM),
	APPLE(Woods.FRUITWOOD.log(), Plants.APPLE, 2, 3, Crown.ROUND),
	PEAR(Woods.FRUITWOOD.log(), Plants.PEAR, 3, 4, Crown.SLIM),
	SWEET_CHERRY(Woods.SWEET_CHERRY.log(), Plants.CHERRY, 2, 3, Crown.ROUND),
	PLUM(Woods.FRUITWOOD.log(), Plants.PLUM, 2, 3, Crown.ROUND),
	WALNUT(Woods.WALNUT.log(), Plants.WALNUT, 3, 4, Crown.ROUND),
	FIG(Woods.FRUITWOOD.log(), Plants.FIG, 1, 2, Crown.ROUND),
	OLIVE(Woods.OLIVE.log(), Plants.OLIVE, 2, 3, Crown.ROUND),
	DATE(Woods.DATE_PALM.log(), Plants.DATE, 1, 2, Crown.PALM),
	HAZEL(Blocks.OAK_LOG, Plants.HAZEL, 1, 2, Crown.BUSH),
	PINE(Woods.PINE.log(), Plants.PINE, 3, 4, Crown.CONE),
	BEECH(Woods.BEECH.log(), Plants.BEECH, 2, 4, Crown.ROUND),
	ASH(Woods.ASH.log(), Plants.ASH, 3, 4, Crown.SLIM),
	WILLOW(Woods.WILLOW.log(), Plants.WILLOW, 2, 3, Crown.ROUND),
	LIME(Woods.LIME.log(), Plants.LIME, 3, 4, Crown.ROUND),
	MAPLE(Woods.MAPLE.log(), Plants.MAPLE, 2, 4, Crown.ROUND),
	ALDER(Woods.ALDER.log(), Plants.ALDER, 3, 4, Crown.SLIM),
	YEW(Woods.YEW.log(), Plants.YEW, 1, 2, Crown.ROUND),
	HOLM_OAK(Woods.HOLM_OAK.log(), Plants.HOLM_OAK, 1, 3, Crown.ROUND),
	LAUREL(Woods.LAUREL.log(), Plants.LAUREL, 1, 2, Crown.CONE),
	EBONY(Woods.EBONY.log(), Plants.EBONY, 2, 4, Crown.SLIM);

	/** In random ticks, of which a block gets one about every 68 seconds. This is about three days. */
	private static final int WILD_TREE_GROWS_ONE_IN = 60;
	/** Fruit trees take their time: six more days. */
	private static final int FRUIT_TREE_GROWS_ONE_IN = 105;

	private static final Map<Block, YoungTree> BY_LEAVES = Arrays.stream(values()).collect(Collectors.toUnmodifiableMap(YoungTree::leaves, kind -> kind));
	private static final Map<Block, List<YoungTree>> BY_SAPLING = Arrays.stream(values()).collect(Collectors.groupingBy(YoungTree::sapling));

	private final Block log;
	private final Block leaves;
	private final Block sapling;
	private final int shortest;
	private final int tallest;
	private final Crown crown;
	private final int growsOneIn;

	YoungTree(final Block log, final Block leaves, final Block sapling, final int shortest, final int tallest, final Crown crown, final int growsOneIn) {
		this.log = log;
		this.leaves = leaves;
		this.sapling = sapling;
		this.shortest = shortest;
		this.tallest = tallest;
		this.crown = crown;
		this.growsOneIn = growsOneIn;
	}

	YoungTree(final Block log, final Block leaves, final Block sapling, final int shortest, final int tallest, final Crown crown) {
		this(log, leaves, sapling, shortest, tallest, crown, WILD_TREE_GROWS_ONE_IN);
	}

	YoungTree(final Block log, final FruitTree tree, final int shortest, final int tallest, final Crown crown) {
		this(log, tree.leaves(), tree.sapling(), shortest, tallest, crown, FRUIT_TREE_GROWS_ONE_IN);
	}

	YoungTree(final Block log, final ForestTree tree, final int shortest, final int tallest, final Crown crown) {
		this(log, tree.leaves(), tree.sapling(), shortest, tallest, crown, WILD_TREE_GROWS_ONE_IN);
	}

	/** How it carries its first leaves. All of them touch the trunk or each other, so none decays. */
	enum Crown {
		ROUND, SLIM, CONE, PALM, BUSH;

		/** Where the leaves are, seen from the highest block of the trunk. */
		List<Vec3i> leaves(final int trunk, final RandomSource random) {
			List<Vec3i> leaves = new ArrayList<>();
			leaves.add(new Vec3i(0, 1, 0));
			switch (this) {
				case ROUND -> {
					around(leaves, 0, 1.0F, random);
					around(leaves, trunk > 2 ? -1 : 1, 0.7F, random);
				}
				case SLIM -> {
					leaves.add(new Vec3i(0, 2, 0));
					around(leaves, 0, 0.9F, random);
					around(leaves, -1, 0.75F, random);
				}
				case CONE -> {
					around(leaves, 0, 0.6F, random);
					for (int layer = -1; layer > -trunk; layer--) {
						around(leaves, layer, 1.0F, random);
					}
				}
				case BUSH -> {
					around(leaves, 0, 0.95F, random);
					around(leaves, trunk > 1 ? -1 : 1, 0.5F, random);
				}
				case PALM -> {
				}
			}

			return leaves;
		}

		private static void around(final List<Vec3i> leaves, final int layer, final float chance, final RandomSource random) {
			for (Direction side : Direction.Plane.HORIZONTAL) {
				if (random.nextFloat() < chance) {
					leaves.add(new Vec3i(side.getStepX(), layer, side.getStepZ()));
				}
			}
		}
	}

	/** Null for leaves that belong to no such tree. */
	public static @Nullable YoungTree of(final BlockState leaves) {
		return BY_LEAVES.get(leaves.getBlock());
	}

	/** For a tree with these leaves and this wood. Some have the wood of a kind and other leaves, such as an azalea. */
	public static @Nullable YoungTree of(final BlockState leaves, final Block log) {
		YoungTree kind = of(leaves);
		return kind != null && kind.log == log ? kind : Arrays.stream(values()).filter(other -> other.log == log).findFirst().orElse(null);
	}

	/** False for a sapling that is grown up at once, such as an azalea or one of another mod. */
	static boolean isSapling(final BlockState state) {
		return BY_SAPLING.containsKey(state.getBlock());
	}

	static YoungTree from(final BlockState sapling, final RandomSource random) {
		List<YoungTree> kinds = BY_SAPLING.get(sapling.getBlock());
		return kinds.get(random.nextInt(kinds.size()));
	}

	/** Where several kinds have the same sapling, the tree that this one grows into. Null: the sapling knows. */
	@Nullable String grownUp() {
		return BY_SAPLING.get(this.sapling).size() > 1 ? this.getSerializedName() : null;
	}

	public Block log() {
		return this.log;
	}

	public Block leaves() {
		return this.leaves;
	}

	public Block sapling() {
		return this.sapling;
	}

	int shortest() {
		return this.shortest;
	}

	int tallest() {
		return this.tallest;
	}

	Crown crown() {
		return this.crown;
	}

	int growsOneIn() {
		return this.growsOneIn;
	}

	/** A palm has nothing but its trunk and its fronds. */
	public boolean hasTwigs() {
		return this.crown != Crown.PALM;
	}

	/** Grows again from what is left in the ground, with many straight rods. */
	public boolean sproutsAgain() {
		return this.crown == Crown.BUSH;
	}

	/** A stump of these sends up new shoots. Conifers, palms and mangroves die when they are cut. */
	public boolean sproutsFromStump() {
		return this.crown != Crown.CONE && this.crown != Crown.PALM && this != MANGROVE;
	}

	/** Whether its branches begin at the ground, as those of a young spruce. */
	public boolean isGreenToTheGround() {
		return this.crown == Crown.CONE;
	}

	/** What peels off it. The same as from its log. */
	public Item bark() {
		return switch (this) {
			case BIRCH -> Woods.BIRCH_BARK;
			case LIME -> Woods.LIME_BAST;
			case WILLOW -> Plants.WILLOW_BARK;
			default -> Harvesting.BARK;
		};
	}

	@Override
	public String getSerializedName() {
		return this.name().toLowerCase(Locale.ROOT);
	}
}
