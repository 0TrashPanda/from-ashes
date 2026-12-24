package dev.trashpanda.fromashes.tools;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.material.Material;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderSet;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.Tool;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.component.Weapon;
import net.minecraft.world.level.block.Block;

import java.util.List;
import java.util.function.Consumer;

/** A tool made of a head, a handle and a binding. What it can do is worked out once, when it is put together. */
public class AssembledToolItem extends Item {
	private final ToolKind kind;

	public AssembledToolItem(final Properties properties, final ToolKind kind) {
		super(properties);
		this.kind = kind;
	}

	public ToolKind kind() {
		return this.kind;
	}

	public ItemStack assemble(final ToolParts parts) {
		Material head = parts.head().value();
		ToolStats stats = ToolStats.of(
			this.kind,
			this.kind.blade() ? head.sharpness() : head.hardness(),
			head.toughness(),
			parts.handle().value().toughness(),
			parts.binding().value().toughness()
		);
		ItemStack stack = new ItemStack(this);
		stack.set(ToolItems.PARTS, parts);
		stack.set(DataComponents.MAX_DAMAGE, stats.uses());
		if (this.kind != ToolKind.SPEAR) {
			stack.set(DataComponents.TOOL, new Tool(List.of(Tool.Rule.minesAndDrops(this.mines(), stats.speed())), 1.0F, 1, true));
		}

		stack.set(DataComponents.WEAPON, new Weapon(this.kind == ToolKind.KNIFE || this.kind == ToolKind.SPEAR ? 1 : 2));
		stack.set(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.builder()
			.add(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_ID, stats.damage(), AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
			.add(Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_ID, this.kind.attackSpeed(), AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
			.build());
		return stack;
	}

	private HolderSet<Block> mines() {
		TagKey<Block> tag = switch (this.kind) {
			case KNIFE -> Ashes.blockTag("mineable/knife");
			case AXE -> BlockTags.MINEABLE_WITH_AXE;
			case HAMMER -> BlockTags.MINEABLE_WITH_PICKAXE;
			case SPEAR -> throw new IllegalStateException("A spear is not for digging");
		};
		return BuiltInRegistries.BLOCK.getOrThrow(tag);
	}

	@Override
	public Component getName(final ItemStack stack) {
		ToolParts parts = stack.get(ToolItems.PARTS);
		return parts == null ? super.getName(stack) : Component.translatable("item.from-ashes.of_material", Material.name(parts.head()), super.getName(stack));
	}

	@Override
	@SuppressWarnings("deprecation")
	public void appendHoverText(final ItemStack stack, final TooltipContext context, final TooltipDisplay display, final Consumer<Component> lines, final TooltipFlag flag) {
		ToolParts parts = stack.get(ToolItems.PARTS);
		if (parts != null) {
			lines.accept(Component.translatable("tooltip.from-ashes.handle", Material.name(parts.handle())).withStyle(ChatFormatting.GRAY));
			lines.accept(Component.translatable("tooltip.from-ashes.binding", Material.name(parts.binding())).withStyle(ChatFormatting.GRAY));
		}
	}
}
