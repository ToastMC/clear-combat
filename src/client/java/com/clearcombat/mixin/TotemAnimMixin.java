package com.clearcombat.mixin;

import com.clearcombat.ClearCombatClient;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Small totem pop: the totem that flies across the screen when one is used is drawn smaller.
 * The game scales the item once (0.8) right before drawing it; that factor is multiplied here. (Scaling the whole
 * pose stack instead does nothing visible, because the camera sits at its origin.)
 */
@Mixin(ScreenEffectRenderer.class)
public abstract class TotemAnimMixin {
	private static final String SCALE = "Lcom/mojang/blaze3d/vertex/PoseStack;scale(FFF)V";

	private static float clearcombat$f(float v) {
		return ClearCombatClient.CONFIG.modEnabled && ClearCombatClient.CONFIG.smallPop ? v * ClearCombatClient.CONFIG.popScale : v;
	}

	@ModifyArg(method = "renderItemActivationAnimation", at = @At(value = "INVOKE", target = SCALE), index = 0)
	private float clearcombat$sx(float v) { return clearcombat$f(v); }

	@ModifyArg(method = "renderItemActivationAnimation", at = @At(value = "INVOKE", target = SCALE), index = 1)
	private float clearcombat$sy(float v) { return clearcombat$f(v); }

	@ModifyArg(method = "renderItemActivationAnimation", at = @At(value = "INVOKE", target = SCALE), index = 2)
	private float clearcombat$sz(float v) { return clearcombat$f(v); }
}
