package com.clearcombat.mixin;

import com.clearcombat.FreeLook;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Freelook: the mouse moves the camera instead of turning the player. */
@Mixin(Entity.class)
public abstract class FreeLookMixin {
	@Inject(method = "turn", at = @At("HEAD"), cancellable = true)
	private void clearcombat$freeLook(double yRot, double xRot, CallbackInfo ci) {
		if (!FreeLook.active()) return;
		if ((Object) this instanceof net.minecraft.world.entity.player.Player p && p == net.minecraft.client.Minecraft.getInstance().player) {
			FreeLook.turn(yRot, xRot);
			ci.cancel();
		}
	}
}
