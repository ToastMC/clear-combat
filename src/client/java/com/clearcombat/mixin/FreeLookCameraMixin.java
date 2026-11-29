package com.clearcombat.mixin;

import com.clearcombat.FreeLook;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Freelook: the camera uses its own angles instead of the player's. */
@Mixin(Camera.class)
public abstract class FreeLookCameraMixin {
	@ModifyVariable(method = "setRotation(FF)V", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private float clearcombat$yaw(float yRot) { return FreeLook.active() ? FreeLook.yaw() : yRot; }

	@ModifyVariable(method = "setRotation(FF)V", at = @At("HEAD"), argsOnly = true, ordinal = 1)
	private float clearcombat$pitch(float xRot) { return FreeLook.active() ? FreeLook.pitch() : xRot; }
}
