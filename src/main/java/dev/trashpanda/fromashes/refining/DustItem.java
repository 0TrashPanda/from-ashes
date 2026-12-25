package dev.trashpanda.fromashes.refining;

import dev.trashpanda.fromashes.geology.Mineral;
import dev.trashpanda.fromashes.geology.Rock;
import dev.trashpanda.fromashes.geology.RockVariety;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.Map;
import java.util.function.Consumer;

/**
 * Fine rock, with the traces that the plain rock holds. Whichever variety it came from, the dust of a rock is the same: what a rich one holds on top
 * comes out by itself. So all of it goes on one stack. Too fine to pick through by hand.
 */
public final class DustItem extends Item implements Washable {
	private final Rock rock;

	public DustItem(final Properties properties, final Rock rock) {
		super(properties);
		this.rock = rock;
	}

	@Override
	public int atOnce() {
		return 4;
	}

	@Override
	public ItemStack sort(final Method method, final RandomSource random) {
		float at = 100.0F * random.nextFloat();
		for (Map.Entry<Mineral, Integer> trace : RockVariety.plain(this.rock).percent().entrySet()) {
			at -= trace.getValue() * Refinable.of(trace.getKey()).yield(method) / 100.0F;
			if (at < 0.0F) {
				return new ItemStack(Refining.clean(trace.getKey()));
			}
		}

		return new ItemStack(Refining.GRIT);
	}

	@Override
	public void appendHoverText(final ItemStack stack, final TooltipContext context, final TooltipDisplay display, final Consumer<Component> lines, final TooltipFlag flag) {
		lines.accept(Component.translatable("tooltip.from-ashes.dust").withStyle(ChatFormatting.GRAY));
		for (Mineral mineral : RockVariety.plain(this.rock).percent().keySet()) {
			if (Refinable.of(mineral).comesOut()) {
				lines.accept(Component.literal(" ").append(new ItemStack(Refining.clean(mineral)).getHoverName()).withStyle(ChatFormatting.DARK_GRAY));
			}
		}
	}
}
