package dev.trashpanda.fromashes.whetstone;

import dev.trashpanda.fromashes.core.Ashes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.dialog.ActionButton;
import net.minecraft.server.dialog.CommonButtonData;
import net.minecraft.server.dialog.CommonDialogData;
import net.minecraft.server.dialog.Dialog;
import net.minecraft.server.dialog.DialogAction;
import net.minecraft.server.dialog.MultiActionDialog;
import net.minecraft.server.dialog.action.StaticAction;
import net.minecraft.server.dialog.body.DialogBody;
import net.minecraft.server.dialog.body.ItemBody;
import net.minecraft.server.dialog.body.PlainMessage;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** The screen for choosing a shape, and the answer the client sends back. */
public final class WhetstoneDialog {
	private static final Identifier ACTION = Ashes.id("whetstone_select");
	private static final int BUTTON_WIDTH = 220;
	private static final double REACH = 8.0;

	private WhetstoneDialog() {
	}

	static Holder<Dialog> create(final BlockPos pos, final ItemStack source, final List<RecipeHolder<WhetstoneShapingRecipe>> recipes) {
		List<DialogBody> body = new ArrayList<>();
		List<ActionButton> buttons = new ArrayList<>();
		body.add(new PlainMessage(Component.translatable("dialog.from-ashes.whetstone.prompt", source.getHoverName()), 260));

		for (RecipeHolder<WhetstoneShapingRecipe> holder : recipes) {
			WhetstoneShapingRecipe recipe = holder.value();
			ItemStackTemplate preview = ItemStackTemplate.fromNonEmptyStack(recipe.assemble(new SingleRecipeInput(source)));
			body.add(new ItemBody(preview, Optional.of(new PlainMessage(recipe.description(), BUTTON_WIDTH)), true, true, 16, 16));

			CompoundTag payload = new CompoundTag();
			payload.putLong("pos", pos.asLong());
			payload.putString("recipe", holder.id().identifier().toString());
			buttons.add(new ActionButton(
				new CommonButtonData(recipe.displayName(), Optional.of(recipe.description()), BUTTON_WIDTH),
				Optional.of(new StaticAction(new ClickEvent.Custom(ACTION, Optional.of(payload))))
			));
		}

		CommonDialogData common = new CommonDialogData(
			Component.translatable("dialog.from-ashes.whetstone.title", source.getHoverName()), Optional.empty(), true, false, DialogAction.CLOSE, body, List.of()
		);
		return Holder.direct(new MultiActionDialog(common, buttons, Optional.empty(), 1));
	}

	/**
	 * Handles a choice. The client can send anything, so everything is checked again here.
	 *
	 * @return whether the message was meant for the whetstone
	 */
	public static boolean handle(final ServerPlayer player, final Identifier id, final Optional<Tag> payload) {
		if (!ACTION.equals(id)) {
			return false;
		}

		if (payload.orElse(null) instanceof CompoundTag tag) {
			ServerLevel level = (ServerLevel) player.level();
			BlockPos pos = BlockPos.of(tag.getLongOr("pos", 0L));
			String recipe = tag.getStringOr("recipe", "");
			if (player.blockPosition().closerThan(pos, REACH) && level.getBlockEntity(pos) instanceof WhetstoneBlockEntity whetstone && !whetstone.isWorking()) {
				Whetstones.recipesFor(level, player.getMainHandItem()).stream()
					.filter(holder -> holder.id().identifier().toString().equals(recipe))
					.findFirst()
					.ifPresent(holder -> whetstone.start(player, holder));
			}
		}

		return true;
	}
}
