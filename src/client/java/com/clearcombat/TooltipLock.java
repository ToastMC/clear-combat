package com.clearcombat;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.world.inventory.Slot;

/** Hold Ctrl over an inventory item and its tooltip stays put, so you can read it (or look at a shulker) without it following the mouse. */
public final class TooltipLock {
	/** True while the locked tooltip is being drawn (stops the mixin from handling its own call). */
	public static boolean inside;
	public static int x, y;
	private static Slot slot;
	private static Object screen;

	private TooltipLock() {}

	/** The slot whose tooltip should be drawn instead of the hovered one, or null to leave vanilla alone. */
	public static Slot resolve(Object currentScreen, Slot hovered, int mx, int my) {
		HudConfig cfg = ClearCombatClient.CONFIG;
		if (screen != currentScreen) { screen = currentScreen; slot = null; }
		boolean ctrl = InputConstants.isKeyDown(InputConstants.KEY_LCONTROL) || InputConstants.isKeyDown(InputConstants.KEY_RCONTROL);
		if (!cfg.modEnabled || !cfg.lockTooltip || !ctrl) { slot = null; return null; }
		if (slot == null && hovered != null && hovered.hasItem()) { slot = hovered; x = mx; y = my; }
		if (slot != null && !slot.hasItem()) slot = null; // the item was taken out: let go
		return slot;
	}
}
