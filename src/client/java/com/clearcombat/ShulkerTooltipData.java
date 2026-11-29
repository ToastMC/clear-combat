package com.clearcombat;

import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.ShulkerBoxBlock;

/** The 27 slots of a shulker box item, plus its dye colour, for the hover preview. */
public record ShulkerTooltipData(NonNullList<ItemStack> slots, int rgb) implements TooltipComponent {

	/** Returns the preview data for a shulker box stack with something inside, otherwise null. */
	public static ShulkerTooltipData of(ItemStack stack) {
		if (!(stack.getItem() instanceof BlockItem bi) || !(bi.getBlock() instanceof ShulkerBoxBlock box)) return null;
		ItemContainerContents contents = stack.get(DataComponents.CONTAINER);
		if (contents == null) return null;
		// the tooltip asks for this every frame while hovering: reuse the result while the contents object is unchanged
		if (contents == cacheContents && box == cacheBox) return cacheData;
		ShulkerTooltipData built = build(box, contents);
		cacheContents = contents;
		cacheBox = box;
		cacheData = built;
		return built;
	}

	private static ItemContainerContents cacheContents;
	private static ShulkerBoxBlock cacheBox;
	private static ShulkerTooltipData cacheData;

	private static ShulkerTooltipData build(ShulkerBoxBlock box, ItemContainerContents contents) {
		NonNullList<ItemStack> slots = NonNullList.withSize(27, ItemStack.EMPTY);
		contents.copyInto(slots);
		boolean any = false;
		for (ItemStack s : slots) if (!s.isEmpty()) { any = true; break; }
		if (!any) return null;
		DyeColor dye = box.getColor();
		return new ShulkerTooltipData(slots, dye == null ? 0x6B4E8F : dye.getTextureDiffuseColor() & 0xFFFFFF);
	}
}
