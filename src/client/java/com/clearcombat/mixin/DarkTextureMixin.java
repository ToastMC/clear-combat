package com.clearcombat.mixin;

import com.clearcombat.ClearCombatClient;
import com.clearcombat.DarkMode;
import net.minecraft.client.renderer.texture.TextureContents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Dark mode for the big container background textures (inventory, chest, creative tabs ...). */
@Mixin(TextureContents.class)
public abstract class DarkTextureMixin {
	@Inject(method = "load(Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/resources/Identifier;)Lnet/minecraft/client/renderer/texture/TextureContents;",
			at = @At("RETURN"))
	private static void clearcombat$dark(ResourceManager rm, Identifier id, CallbackInfoReturnable<TextureContents> cir) {
		if (!ClearCombatClient.CONFIG.modEnabled || !ClearCombatClient.CONFIG.darkMode || cir.getReturnValue() == null) return;
		String path = id.getPath();
		if (id.getNamespace().equals("minecraft")) {
			if (DarkMode.isMenuTexture(path)) DarkMode.recolor(cir.getReturnValue().image());
		} else if (path.startsWith("textures/gui/") && DarkMode.looksLikeOtherModPanel(path, cir.getReturnValue().image())) {
			DarkMode.recolor(cir.getReturnValue().image());
		}
	}
}
