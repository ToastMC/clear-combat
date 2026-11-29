package com.clearcombat.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Gives the inventory tweaks access to the hovered slot, slot clicks and the vanilla drag-split state. */
@Mixin(AbstractContainerScreen.class)
public interface AbstractContainerScreenAccessor {
	@Invoker("getHoveredSlot")
	Slot clearcombat$getHoveredSlot(double x, double y);

	@Invoker("slotClicked")
	void clearcombat$slotClicked(Slot slot, int slotId, int button, ContainerInput input);

	@Accessor("isQuickCrafting")
	boolean clearcombat$getIsQuickCrafting();

	@Accessor("isQuickCrafting")
	void clearcombat$setIsQuickCrafting(boolean v);

	@Accessor("quickCraftingButton")
	int clearcombat$getQuickCraftingButton();

	@Accessor("skipNextRelease")
	void clearcombat$setSkipNextRelease(boolean v);
}
