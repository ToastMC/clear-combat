package com.clearcombat.mixin;

import com.clearcombat.ClearCombatClient;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Low fire: slides the on-fire screen overlay down so it doesn't block your view. */
@Mixin(ScreenEffectRenderer.class)
public class FireMixin {
	@Inject(method = "submitFire", at = @At("HEAD"))
	private static void clearcombat$fireDown(PoseStack pose, SubmitNodeCollector collector, TextureAtlasSprite sprite, CallbackInfo ci) {
		if (ClearCombatClient.CONFIG.modEnabled && ClearCombatClient.CONFIG.lowFire) pose.translate(0f, -ClearCombatClient.CONFIG.lowFireAmount, 0f);
	}

	@Inject(method = "submitFire", at = @At("RETURN"))
	private static void clearcombat$fireBack(PoseStack pose, SubmitNodeCollector collector, TextureAtlasSprite sprite, CallbackInfo ci) {
		if (ClearCombatClient.CONFIG.modEnabled && ClearCombatClient.CONFIG.lowFire) pose.translate(0f, ClearCombatClient.CONFIG.lowFireAmount, 0f);
	}
}
