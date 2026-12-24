package dev.trashpanda.fromashes.tally;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesModule;
import dev.trashpanda.fromashes.core.BlockNoises;
import dev.trashpanda.fromashes.core.CuttingTools;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.level.block.Blocks;

import java.util.List;

/**
 * A bone to count days on. It never looks at the clock or the season: whoever cuts the notches keeps the count, and gets it
 * wrong when they forget one. For the same reason nothing stops a second notch on one day, as that would tell the time.
 */
public final class TallyBones implements AshesModule {
	/** The size of the bone. It has nothing to do with the length of a year, or a full bone would give that away. */
	public static final int ROOM = 64;
	public static final DataComponentType<Integer> NOTCHES = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Ashes.id("notches"),
		new DataComponentType.Builder<Integer>().persistent(ExtraCodecs.POSITIVE_INT).networkSynchronized(ByteBufCodecs.VAR_INT).build());
	public static final Item TALLY_BONE = Ashes.item("tally_bone", TallyBoneItem::new, new Item.Properties().stacksTo(1).component(NOTCHES, 1));

	private static final AttachmentType<Carving> CARVING = AttachmentRegistry.create(Ashes.id("carving"));

	@Override
	public void initialize() {
		UseItemCallback.EVENT.register((player, level, hand) -> use(player, hand));
	}

	public static int notches(final ItemStack bone) {
		return bone.getOrDefault(NOTCHES, 0);
	}

	public static ItemStack withNotches(final int notches) {
		ItemStack bone = new ItemStack(TALLY_BONE);
		bone.set(NOTCHES, notches);
		// The item model shows roughly how full it is.
		bone.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of((float) notches), List.of(), List.of(), List.of()));
		return bone;
	}

	private static InteractionResult use(final Player player, final InteractionHand hand) {
		ItemStack bone = player.getOffhandItem();
		if (hand != InteractionHand.MAIN_HAND || player.isSpectator() || !player.getMainHandItem().is(CuttingTools.TAG)
			|| !bone.is(Items.BONE) && !bone.is(TALLY_BONE)) {
			return InteractionResult.PASS;
		}

		if (player instanceof ServerPlayer carver) {
			stroke(carver, bone);
		}

		return InteractionResult.SUCCESS;
	}

	private static void stroke(final ServerPlayer player, final ItemStack bone) {
		ServerLevel level = player.level();
		Carving before = player.getAttachedOrElse(CARVING, Carving.NONE);
		Carving carving = before.stroke(level.getGameTime());
		if (carving == before) {
			return;
		}

		player.setAttached(CARVING, carving);
		if (carving.over()) {
			return;
		}

		int notches = bone.is(TALLY_BONE) ? notches(bone) : 0;
		if (notches >= ROOM) {
			if (carving.begins()) {
				player.sendOverlayMessage(Component.translatable("message.from-ashes.tally_bone.full"));
			}

			return;
		}

		scrape(level, player, carving);
		if (carving.cutsNotch()) {
			ItemStack others = bone.copyWithCount(bone.getCount() - 1);
			player.setItemInHand(InteractionHand.OFF_HAND, withNotches(notches + 1));
			if (!others.isEmpty()) {
				player.getInventory().placeItemBackInInventory(others, Prediction.SERVER_ONLY);
			}

			CuttingTools.wear(player.getMainHandItem(), player);
		}
	}

	private static void scrape(final ServerLevel level, final ServerPlayer player, final Carving carving) {
		if (carving.cutsNotch()) {
			BlockNoises.place(level, player.blockPosition(), Blocks.BONE_BLOCK, 0.5F, 1.5F);
		} else if (carving.strokes() % 2 == 1) {
			level.playSound(null, player.blockPosition(), SoundEvents.AXE_SCRAPE, SoundSource.PLAYERS, 0.3F, 1.3F + 0.2F * level.getRandom().nextFloat());
		}

		var hand = player.getEyePosition().add(player.getLookAngle().scale(0.6)).add(0.0, -0.3, 0.0);
		level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, Items.BONE), hand.x, hand.y, hand.z, 1, 0.05, 0.05, 0.05, 0.02);
	}
}
