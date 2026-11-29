package com.clearcombat;

/** Smooth zoom: a multiplier applied to the camera field of view while the zoom key is held. */
public final class Zoom {
	private static boolean held;
	private static float factor = 1f;
	private static long lastNanos = System.nanoTime();

	private Zoom() {}

	public static void setHeld(boolean h) { held = h; }
	public static boolean isHeld() { return held; }

	/** Called once per frame from the camera mixin with the normal FOV; returns the zoomed FOV. */
	public static float apply(float fov) {
		HudConfig cfg = ClearCombatClient.CONFIG;
		if (!cfg.modEnabled) return fov;
		long now = System.nanoTime();
		float dt = Math.min(0.1f, (now - lastNanos) / 1.0e9f);
		lastNanos = now;
		float target = held ? 1f / Math.max(1.1f, cfg.zoomLevel) : 1f;
		if (cfg.smoothZoom) {
			factor += (target - factor) * (1f - (float) Math.exp(-dt * 16f));
			if (Math.abs(target - factor) < 0.002f) factor = target;
		} else {
			factor = target;
		}
		return factor == 1f ? fov : Math.max(1f, fov * factor);
	}

	/** Mouse wheel while zooming. Returns true if the scroll was used up. */
	public static boolean scroll(double dy) {
		HudConfig cfg = ClearCombatClient.CONFIG;
		if (!cfg.modEnabled || !held || !cfg.scrollZoom || dy == 0) return false;
		float step = dy > 0 ? 1.15f : 1f / 1.15f; // each notch changes zoom by 15%, so it stays easy to control when far in
		cfg.zoomLevel = Math.max(1.5f, Math.min(50f, cfg.zoomLevel * step));
		return true;
	}
}
