package com.clearcombat.mixin;

import com.clearcombat.ClearCombatClient;
import com.clearcombat.ShulkerTooltipData;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

/** Gives shulker boxes a tooltip image (the contents grid). */
@Mixin(ItemStack.class)
public abstract class ItemStackMixin {
	@Inject(method = "getTooltipImage", at = @At("RETURN"), cancellable = true)
	private void clearcombat$shulkerImage(CallbackInfoReturnable<Optional<TooltipComponent>> cir) {
		if (!ClearCombatClient.CONFIG.modEnabled || !ClearCombatClient.CONFIG.shulkerPreview || cir.getReturnValue().isPresent()) return;
		// like ShulkerBoxTooltip: the preview shows while Shift is held (switch this off in settings to always show it)
		if (ClearCombatClient.CONFIG.shulkerNeedsShift
				&& !InputConstants.isKeyDown(InputConstants.KEY_LSHIFT) && !InputConstants.isKeyDown(InputConstants.KEY_RSHIFT)) return;
		ShulkerTooltipData data = ShulkerTooltipData.of((ItemStack) (Object) this);
		if (data != null) cir.setReturnValue(Optional.of(data));
	}
}
