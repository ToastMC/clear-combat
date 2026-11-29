package com.clearcombat.mixin;

import com.clearcombat.ClearCombatClient;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hotbar opacity: draws the hotbar frame sprites with a lower alpha. */
@Mixin(GuiGraphicsExtractor.class)
public abstract class HotbarAlphaMixin {
	@Shadow public abstract void blitSprite(RenderPipeline pipeline, Identifier sprite, int x, int y, int w, int h, int color);

	@Shadow public abstract void fill(int x0, int y0, int x1, int y1, int color);

	@Inject(method = "blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V",
			at = @At("HEAD"), cancellable = true)
	private void clearcombat$hotbarAlpha(RenderPipeline pipeline, Identifier sprite, int x, int y, int w, int h, CallbackInfo ci) {
		var cfg = ClearCombatClient.CONFIG;
		if (!cfg.modEnabled) return;
		// this runs for every sprite the game draws: bail out cheaply before any string work
		if (!cfg.cleanSelection && !cfg.armorLeft && cfg.hotbarAlpha >= 0.999f) return;
		if (ClearCombatClient.CONFIG.cleanSelection && sprite.getNamespace().equals("minecraft") && sprite.getPath().equals("hud/hotbar_selection")) {
			// no box and no line: a soft highlight over the slot marks the selection
			fill(x + 3, y + 3, x + w - 3, y + h - 3, 0x38FFFFFF);
			ci.cancel();
			return;
		}
		if (ClearCombatClient.CONFIG.armorLeft && ClearCombatClient.CONFIG.on("armoricons") && sprite.getNamespace().equals("minecraft")
				&& (sprite.getPath().equals("hud/hotbar_offhand_left") || sprite.getPath().equals("hud/hotbar_offhand_right"))) {
			ci.cancel(); // the vanilla offhand slot is replaced by our panel
			return;
		}
		float a = ClearCombatClient.CONFIG.hotbarAlpha;
		if (a >= 0.999f) return;
		String path = sprite.getPath();
		if (!sprite.getNamespace().equals("minecraft")) return;
		if (!(path.equals("hud/hotbar") || path.equals("hud/hotbar_offhand_left") || path.equals("hud/hotbar_offhand_right"))) return;
		int alpha = Math.round(Math.max(0f, a) * 255f);
		blitSprite(pipeline, sprite, x, y, w, h, (alpha << 24) | 0xFFFFFF);
		ci.cancel();
	}
}
