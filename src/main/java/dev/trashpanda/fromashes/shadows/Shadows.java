package dev.trashpanda.fromashes.shadows;

import java.util.List;
import java.util.Optional;
import dev.trashpanda.fromashes.climate.Sun;
import dev.trashpanda.fromashes.climate.SunPath;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesModule;
import dev.trashpanda.fromashes.core.BlockNoises;
import dev.trashpanda.fromashes.geology.LooseRockBlock;
import dev.trashpanda.fromashes.weather.LocalWeather;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.LodestoneTracker;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** A post whose shadow tells how far the year is, to those who mark where it ends. Nothing here names a date. */
public final class Shadows implements AshesModule {
	/** Blocks. The shadow is not drawn beyond this, and marks need a post this close. */
	public static final int REACH = 5;
	public static final float POST_HEIGHT = 1.5F;

	public static final ShadowPostBlock POST = Ashes.block("shadow_post", ShadowPostBlock::new,
		BlockBehaviour.Properties.of().noCollision().noOcclusion().strength(0.3F).sound(BlockSoundSets.WOOD).pushReaction(PushReaction.POPPED));
	public static final ShadowMarkBlock MARK = Ashes.block("shadow_mark", ShadowMarkBlock::new,
		BlockBehaviour.Properties.of().noCollision().noOcclusion().dynamicShape().noLootTable().strength(0.3F).sound(BlockSoundSets.STONE).pushReaction(PushReaction.POPPED));
	public static final BlockEntityType<ShadowPostBlockEntity> POST_ENTITY = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE, Ashes.id("shadow_post"), FabricBlockEntityTypeBuilder.create(ShadowPostBlockEntity::new, POST).build()
	);
	public static final BlockEntityType<ShadowMarkBlockEntity> MARK_ENTITY = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE, Ashes.id("shadow_mark"), FabricBlockEntityTypeBuilder.create(ShadowMarkBlockEntity::new, MARK).build()
	);

	/** So far north that it is north from everywhere. */
	private static final BlockPos NORTH = new BlockPos(0, 64, -29_000_000);
	/** A stone of magnetite turns one end to the north, by night and under the ground too. Elsewhere than in this world it only spins. */
	public static final Item HANGING_LODESTONE = Ashes.item("hanging_lodestone", Item::new, new Item.Properties().stacksTo(1)
		.component(DataComponents.LODESTONE_TRACKER, new LodestoneTracker(Optional.of(GlobalPos.of(Level.OVERWORLD, NORTH)), false))
		.component(DataComponents.LORE, new ItemLore(List.of(Component.translatable("tooltip.from-ashes.hanging_lodestone").withStyle(style -> style.withColor(ChatFormatting.GRAY).withItalic(false))))));

	@Override
	public void initialize() {
		Ashes.item("shadow_post", properties -> new BlockItem(POST, properties), new Item.Properties().useBlockDescriptionPrefix());
		UseBlockCallback.EVENT.register(Shadows::mark);
	}

	/** From the foot of a post to the end of its shadow, or null when it has none. */
	public static @Nullable Vec3 shadow(final Level level, final BlockPos post) {
		if (level.dimension() != Level.OVERWORLD || LocalWeather.isOvercast(level, post) || !level.canSeeSky(post.above())) {
			return null;
		}

		float tilt = Sun.tilt(level);
		float angle = Sun.angle(level, post);
		return SunPath.height(tilt, angle) <= 0.01F ? null
			: new Vec3(POST_HEIGHT * SunPath.east(tilt, angle), 0.0, -POST_HEIGHT * SunPath.north(tilt));
	}

	/** Near a post a loose rock lies exactly where you point, instead of somewhere in its block. */
	private static InteractionResult mark(final Player player, final Level level, final InteractionHand hand, final BlockHitResult hit) {
		ItemStack held = player.getItemInHand(hand);
		BlockState clicked = level.getBlockState(hit.getBlockPos());
		if (!(held.getItem() instanceof BlockItem item && item.getBlock() instanceof LooseRockBlock) || !player.mayBuild() || player.isSpectator()) {
			return InteractionResult.PASS;
		}

		// Snow and grass make way, like for any other block.
		boolean makesWay = clicked.canBeReplaced();
		BlockPos pos = makesWay ? hit.getBlockPos() : hit.getBlockPos().above();
		if (!makesWay && hit.getDirection() != Direction.UP || !level.getBlockState(pos).canBeReplaced() || !level.getFluidState(pos).isEmpty()
			|| !level.mayInteract(player, pos) || !MARK.defaultBlockState().canSurvive(level, pos) || !isNearPost(level, pos)) {
			return InteractionResult.PASS;
		}

		if (level instanceof ServerLevel server) {
			level.setBlock(pos, MARK.defaultBlockState(), Block.UPDATE_ALL);
			if (level.getBlockEntity(pos) instanceof ShadowMarkBlockEntity mark) {
				Vec3 at = hit.getLocation();
				mark.lay(held.consumeAndReturn(1, player), pixel(at.x - pos.getX()), pixel(at.z - pos.getZ()));
			}

			BlockNoises.place(server, pos, MARK, 0.6F, 1.3F);
		}

		return InteractionResult.SUCCESS;
	}

	private static int pixel(final double inBlock) {
		return Math.clamp((int) Math.floor(inBlock * 16.0), 0, 15);
	}

	private static boolean isNearPost(final Level level, final BlockPos pos) {
		for (BlockPos near : BlockPos.betweenClosed(pos.offset(-REACH, -1, -REACH), pos.offset(REACH, 1, REACH))) {
			if (level.getBlockState(near).is(POST)) {
				return true;
			}
		}

		return false;
	}
}
