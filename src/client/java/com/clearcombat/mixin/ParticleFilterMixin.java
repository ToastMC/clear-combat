package com.clearcombat.mixin;

import com.clearcombat.ClearCombatClient;
import com.clearcombat.HudConfig;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.ParticleTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Particle reduction: hides totem, explosion and potion-swirl particles and can thin out all the others. */
@Mixin(ParticleEngine.class)
public abstract class ParticleFilterMixin {
	@Inject(method = "createParticle", at = @At("HEAD"), cancellable = true)
	private void clearcombat$filter(ParticleOptions options, double x, double y, double z, double vx, double vy, double vz,
								 CallbackInfoReturnable<Particle> cir) {
		HudConfig c = ClearCombatClient.CONFIG;
		if (!c.modEnabled) return;
		ParticleType<?> t = options.getType();
		if ((c.hideTotemParticles && t == ParticleTypes.TOTEM_OF_UNDYING)
				|| (c.hideExplosionParticles && (t == ParticleTypes.EXPLOSION || t == ParticleTypes.EXPLOSION_EMITTER || t == ParticleTypes.POOF))
				|| (c.hideEffectParticles && t == ParticleTypes.ENTITY_EFFECT)
				|| (c.particleAmount < 0.999f && Math.random() > c.particleAmount)) {
			cir.setReturnValue(null);
		}
	}
}
