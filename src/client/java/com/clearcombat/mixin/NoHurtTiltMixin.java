package com.clearcombat.mixin;

import com.clearcombat.ClearCombatClient;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Animation reduction: no screen tilt when you take damage. */
@Mixin(GameRenderer.class)
public abstract class NoHurtTiltMixin {
	@Inject(method = "bobHurt", at = @At("HEAD"), cancellable = true)
	private void clearcombat$noTilt(CameraRenderState state, PoseStack pose, CallbackInfo ci) {
		if (ClearCombatClient.CONFIG.modEnabled && ClearCombatClient.CONFIG.noHurtTilt) ci.cancel();
	}
}
