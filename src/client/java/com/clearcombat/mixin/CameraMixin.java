package com.clearcombat.mixin;

import com.clearcombat.Zoom;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Applies the zoom multiplier to the world field of view (the held item's FOV is left alone). */
@Mixin(Camera.class)
public class CameraMixin {
	@Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
	private void clearcombat$zoom(float partialTicks, CallbackInfoReturnable<Float> cir) {
		cir.setReturnValue(Zoom.apply(cir.getReturnValue()));
	}
}
