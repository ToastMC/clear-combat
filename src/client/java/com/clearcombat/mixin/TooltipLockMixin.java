package com.clearcombat.mixin;

import com.clearcombat.TooltipLock;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Ctrl lock: while Ctrl is held the tooltip of the first item you hovered stays where it was. Clicks still go to the real slot under the mouse. */
@Mixin(AbstractContainerScreen.class)
public abstract class TooltipLockMixin {
	@Shadow protected Slot hoveredSlot;
	@Shadow protected abstract void extractTooltip(GuiGraphicsExtractor g, int mx, int my);

	@Inject(method = "extractTooltip(Lnet/minecraft/client/gui/GuiGraphicsExtractor;II)V", at = @At("HEAD"), cancellable = true)
	private void clearcombat$lock(GuiGraphicsExtractor g, int mx, int my, CallbackInfo ci) {
		if (TooltipLock.inside) return;
		Slot locked = TooltipLock.resolve(this, hoveredSlot, mx, my);
		if (locked == null) return;
		Slot real = hoveredSlot;
		TooltipLock.inside = true;
		try {
			hoveredSlot = locked;
			extractTooltip(g, TooltipLock.x, TooltipLock.y);
		} finally {
			hoveredSlot = real;
			TooltipLock.inside = false;
		}
		ci.cancel();
	}
}
