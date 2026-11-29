package com.clearcombat.mixin;

import com.clearcombat.ClearCombatClient;
import com.clearcombat.DarkMode;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Dark mode for GUI atlas sprites (buttons, slots, tabs ...). */
@Mixin(SpriteContents.class)
public abstract class DarkSpriteMixin {
	@Shadow @Final private Identifier name;
	@Shadow @Final private NativeImage originalImage;

	@Inject(method = "<init>(Lnet/minecraft/resources/Identifier;Lnet/minecraft/client/resources/metadata/animation/FrameSize;Lcom/mojang/blaze3d/platform/NativeImage;Ljava/util/Optional;Ljava/util/List;Ljava/util/Optional;)V",
			at = @At("TAIL"))
	private void clearcombat$dark(CallbackInfo ci) {
		if (!ClearCombatClient.CONFIG.modEnabled || !ClearCombatClient.CONFIG.darkMode) return;
		if (name.getNamespace().equals("minecraft")) {
			if (DarkMode.isHudSprite(name.getPath())) { if (ClearCombatClient.CONFIG.darkHotbar) DarkMode.recolor(originalImage, true); }
			else if (DarkMode.isMenuSprite(name.getPath())) DarkMode.recolor(originalImage);
		} else if (DarkMode.looksLikeOtherModPanel(name.getPath(), originalImage)) {
			DarkMode.recolor(originalImage); // menus from other mods that use ordinary GUI sprites
		}
	}
}
