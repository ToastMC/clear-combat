package com.clearcombat;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;

/** Ctrl + mouse wheel changes your creative flight speed. Only ever applies in creative mode. */
public final class FlightSpeed {
	private static final float VANILLA = 0.05f;
	private static boolean applied = false;
	/** When the speed was last changed, for the on-screen message. */
	public static long changedAt = 0;

	private FlightSpeed() {}

	public static boolean ctrlDown() {
		return InputConstants.isKeyDown(InputConstants.KEY_LCONTROL) || InputConstants.isKeyDown(InputConstants.KEY_RCONTROL);
	}

	private static boolean inCreative(Minecraft mc) {
		return mc.player != null && mc.player.isCreative();
	}

	/** Mouse wheel with Ctrl held. Returns true if the scroll was used. */
	public static boolean scroll(double dy) {
		Minecraft mc = Minecraft.getInstance();
		HudConfig cfg = ClearCombatClient.CONFIG;
		if (dy == 0 || !cfg.modEnabled || !cfg.flightScroll || !inCreative(mc) || !ctrlDown()) return false;
		float step = dy > 0 ? 1.2f : 1f / 1.2f;
		cfg.flightMult = Math.max(0.25f, Math.min(50f, cfg.flightMult * step));
		if (Math.abs(cfg.flightMult - 1f) < 0.06f) cfg.flightMult = 1f; // snap back to vanilla speed
		changedAt = System.currentTimeMillis();
		cfg.save();
		return true;
	}

	/** Every tick: keep the player's flying speed at vanilla * multiplier (creative only). */
	public static void tick(Minecraft mc) {
		if (mc.player == null) { applied = false; return; }
		var abilities = mc.player.getAbilities();
		HudConfig cfg = ClearCombatClient.CONFIG;
		if (cfg.modEnabled && inCreative(mc) && cfg.flightScroll) {
			abilities.setFlyingSpeed(VANILLA * cfg.flightMult);
			applied = true;
		} else if (applied) {
			abilities.setFlyingSpeed(VANILLA);
			applied = false;
		}
	}
}
