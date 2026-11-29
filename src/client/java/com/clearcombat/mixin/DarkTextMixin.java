package com.clearcombat.mixin;

import com.clearcombat.DarkMode;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Dark mode: dark-grey menu labels become light so they stay readable on dark panels. */
@Mixin(GuiGraphicsExtractor.class)
public abstract class DarkTextMixin {
	@ModifyVariable(method = "text(Lnet/minecraft/client/gui/Font;Ljava/lang/String;IIIZ)V", at = @At("HEAD"), argsOnly = true, ordinal = 2)
	private int clearcombat$a(int c) { return DarkMode.text(c); }

	@ModifyVariable(method = "text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)V", at = @At("HEAD"), argsOnly = true, ordinal = 2)
	private int clearcombat$b(int c) { return DarkMode.text(c); }

	@ModifyVariable(method = "text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;IIIZ)V", at = @At("HEAD"), argsOnly = true, ordinal = 2)
	private int clearcombat$c(int c) { return DarkMode.text(c); }

	@ModifyVariable(method = "text(Lnet/minecraft/client/gui/Font;Ljava/lang/String;III)V", at = @At("HEAD"), argsOnly = true, ordinal = 2)
	private int clearcombat$d(int c) { return DarkMode.text(c); }

	@ModifyVariable(method = "text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;III)V", at = @At("HEAD"), argsOnly = true, ordinal = 2)
	private int clearcombat$e(int c) { return DarkMode.text(c); }

	@ModifyVariable(method = "text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;III)V", at = @At("HEAD"), argsOnly = true, ordinal = 2)
	private int clearcombat$f(int c) { return DarkMode.text(c); }
}
