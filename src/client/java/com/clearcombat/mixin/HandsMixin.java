package com.clearcombat.mixin;

import com.clearcombat.ClearCombatClient;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Low shield: draws a held shield lower on the screen. */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public class HandsMixin {
	@Inject(method = "submitArmWithItem", at = @At("HEAD"))
	private void clearcombat$shieldDown(PlayerRenderState player, FirstPersonHandsAndItemsRenderState state,
									 float a, float b, InteractionHand hand, float c, ItemStack stack, float d,
									 PoseStack pose, SubmitNodeCollector collector, int light, CallbackInfo ci) {
		if (ClearCombatClient.CONFIG.modEnabled && ClearCombatClient.CONFIG.lowShield && stack.is(Items.SHIELD)) pose.translate(0f, -ClearCombatClient.CONFIG.lowShieldAmount, 0f);
		if (ClearCombatClient.CONFIG.modEnabled && ClearCombatClient.CONFIG.smallTotem && stack.is(Items.TOTEM_OF_UNDYING)) clearcombat$scaleAround(pose, hand, ClearCombatClient.CONFIG.totemScale);
	}

	@Inject(method = "submitArmWithItem", at = @At("RETURN"))
	private void clearcombat$shieldBack(PlayerRenderState player, FirstPersonHandsAndItemsRenderState state,
									 float a, float b, InteractionHand hand, float c, ItemStack stack, float d,
									 PoseStack pose, SubmitNodeCollector collector, int light, CallbackInfo ci) {
		if (ClearCombatClient.CONFIG.modEnabled && ClearCombatClient.CONFIG.lowShield && stack.is(Items.SHIELD)) pose.translate(0f, ClearCombatClient.CONFIG.lowShieldAmount, 0f);
		if (ClearCombatClient.CONFIG.modEnabled && ClearCombatClient.CONFIG.smallTotem && stack.is(Items.TOTEM_OF_UNDYING)) clearcombat$scaleAround(pose, hand, 1f / ClearCombatClient.CONFIG.totemScale);
	}

	/** Scales around the spot where the held item sits, so it shrinks in place instead of sliding toward the centre. */
	private static void clearcombat$scaleAround(PoseStack pose, InteractionHand hand, float s) {
		boolean rightArm = (hand == InteractionHand.MAIN_HAND)
				== (net.minecraft.client.Minecraft.getInstance().options.mainHand().get() == net.minecraft.world.entity.HumanoidArm.RIGHT);
		float ax = rightArm ? 0.56f : -0.56f, ay = -0.52f, az = -0.72f;
		pose.translate(ax, ay, az);
		pose.scale(s, s, s);
		pose.translate(-ax, -ay, -az);
	}
}
