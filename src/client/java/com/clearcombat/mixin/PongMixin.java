package com.clearcombat.mixin;

import com.clearcombat.HudStats;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.ping.ClientboundPongResponsePacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Reads the answer to our own ping requests, so the ping row works even when the server hides tab-list latency. */
@Mixin(ClientPacketListener.class)
public abstract class PongMixin {
	@Inject(method = "handlePongResponse", at = @At("HEAD"))
	private void clearcombat$pong(ClientboundPongResponsePacket packet, CallbackInfo ci) {
		HudStats.onPong(packet.time());
	}
}
