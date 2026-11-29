package com.clearcombat.mixin;

import com.clearcombat.ClearCombatClient;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** With the armor + offhand panel on the left, the vanilla offhand slot item is hidden (our panel already shows it). */
@Mixin(Hud.class)
public abstract class HudOffhandMixin {
	@Inject(method = "extractSlot(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IILnet/minecraft/client/DeltaTracker;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;I)V",
			at = @At("HEAD"), cancellable = true)
	private void clearcombat$hideOffhand(GuiGraphicsExtractor g, int x, int y, DeltaTracker delta, Player player, ItemStack stack, int seed, CallbackInfo ci) {
		if (ClearCombatClient.CONFIG.modEnabled && ClearCombatClient.CONFIG.armorLeft && ClearCombatClient.CONFIG.on("armoricons") && stack == player.getOffhandItem() && !stack.isEmpty()) ci.cancel();
	}
}
