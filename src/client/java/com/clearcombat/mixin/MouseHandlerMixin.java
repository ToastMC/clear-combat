package com.clearcombat.mixin;

import com.clearcombat.FlightSpeed;
import com.clearcombat.HudStats;
import com.clearcombat.Zoom;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Counts every real mouse press (the game itself only looks at the mouse once per tick). */
@Mixin(MouseHandler.class)
public class MouseHandlerMixin {
	@Inject(method = "onButton", at = @At("HEAD"))
	private void clearcombat$countClick(long window, MouseButtonInfo info, int action, CallbackInfo ci) {
		if (!com.clearcombat.ClearCombatClient.CONFIG.modEnabled) return;
		if (action != 1) return; // 1 = press
		Minecraft mc = Minecraft.getInstance();
		if (mc.gui.screen() != null) return;
		InputConstants.Key key = InputConstants.Type.MOUSE.getOrCreate(info.button());
		if (mc.options.keyAttack.matches(key)) HudStats.clickLeft();
		if (mc.options.keyUse.matches(key)) HudStats.clickRight();
	}

	/** While zooming, the mouse wheel changes the zoom instead of the hotbar slot. */
	@Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
	private void clearcombat$scrollZoom(long window, double xOffset, double yOffset, CallbackInfo ci) {
		if (!com.clearcombat.ClearCombatClient.CONFIG.modEnabled) return;
		if (Minecraft.getInstance().gui.screen() != null) return;
		if (FlightSpeed.scroll(yOffset) || Zoom.scroll(yOffset)) { ci.cancel(); return; }
		if (com.clearcombat.ClearCombatClient.CONFIG.noScroll) ci.cancel(); // no hotbar scrolling
	}
}
