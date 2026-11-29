package com.clearcombat.mixin;

import com.clearcombat.ClearCombatClient;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Fullbright: after the game works out the lightmap, push it to the night-vision look. */
@Mixin(LightmapRenderStateExtractor.class)
public class LightmapMixin {
	@Inject(method = "extract", at = @At("RETURN"))
	private void clearcombat$fullbright(LightmapRenderState state, float partialTicks, CallbackInfo ci) {
		if (!ClearCombatClient.CONFIG.modEnabled || !ClearCombatClient.CONFIG.fullbright) return;
		state.nightVisionEffectIntensity = 1.0f;
		state.nightVisionColor = new Vector3f(1f, 1f, 1f);
		state.darknessEffectScale = 0f;
		state.needsUpdate = true;
	}
}
