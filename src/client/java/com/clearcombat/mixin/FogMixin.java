package com.clearcombat.mixin;

import com.clearcombat.ClearCombatClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.world.effect.MobEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * "No fog": pushes the fog distances out of sight.
 * Runs when the fog data is first built (before Sodium / Iris copy it, hence the low priority number)
 * and again right before it is uploaded to the shader.
 */
@Mixin(value = FogRenderer.class, priority = 100)
public abstract class FogMixin {
	@Inject(method = "setupFog(Lnet/minecraft/client/Camera;ILnet/minecraft/client/DeltaTracker;FLnet/minecraft/client/multiplayer/ClientLevel;)Lnet/minecraft/client/renderer/fog/FogData;",
			at = @At("RETURN"))
	private void clearcombat$noFogSetup(net.minecraft.client.Camera camera, int renderDistance, net.minecraft.client.DeltaTracker delta,
			float darken, net.minecraft.client.multiplayer.ClientLevel level, CallbackInfoReturnable<FogData> cir) {
		clearcombat$apply(cir.getReturnValue());
	}

	@Inject(method = "updateBuffer(Lnet/minecraft/client/renderer/fog/FogData;)V", at = @At("HEAD"))
	private void clearcombat$noFogUpload(FogData data, CallbackInfo ci) {
		clearcombat$apply(data);
	}

	private static void clearcombat$apply(FogData data) {
		if (data == null || !ClearCombatClient.CONFIG.modEnabled || !ClearCombatClient.CONFIG.noFog) return;
		// Sodium copies these values when setupFog returns and Iris reads them for its uniforms; this runs first (priority),
		// so both see the cleared fog. A shader pack that computes its own fog is outside what we can change.
		float far = 1.0E7f;
		data.renderDistanceStart = far - 1f;
		data.renderDistanceEnd = far;
		data.skyEnd = far;
		data.cloudEnd = far;
		// water, lava and blindness fog stay, so those still look and behave like vanilla
		var p = Minecraft.getInstance().player;
		if (p != null && !p.isUnderWater() && !p.isInLava() && !p.hasEffect(MobEffects.BLINDNESS) && !p.hasEffect(MobEffects.DARKNESS)) {
			data.environmentalStart = far - 1f;
			data.environmentalEnd = far;
		}
	}
}
