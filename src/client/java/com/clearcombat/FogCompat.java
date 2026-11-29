package com.clearcombat;

import net.fabricmc.loader.api.FabricLoader;

/** Detects Sodium / Sodium Extra / Iris (and an active shader pack) so "No fog" can explain what it is working with. */
public final class FogCompat {
	private FogCompat() {}

	public static boolean sodium() { return FabricLoader.getInstance().isModLoaded("sodium"); }
	public static boolean sodiumExtra() { return FabricLoader.getInstance().isModLoaded("sodium-extra"); }
	public static boolean iris() { return FabricLoader.getInstance().isModLoaded("iris"); }

	/** True while Iris is running a shader pack (looked up by reflection, so Iris stays optional). */
	public static boolean shaderPackActive() {
		if (!iris()) return false;
		try {
			Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
			Object inst = api.getMethod("getInstance").invoke(null);
			return (boolean) api.getMethod("isShaderPackInUse").invoke(inst);
		} catch (Throwable t) {
			return false;
		}
	}

	/** One line for the settings screen. */
	public static String status() {
		StringBuilder sb = new StringBuilder("Fog: ");
		boolean any = false;
		if (sodium()) { sb.append("Sodium"); any = true; }
		if (sodiumExtra()) { sb.append(any ? ", " : "").append("Sodium Extra"); any = true; }
		if (iris()) { sb.append(any ? ", " : "").append("Iris").append(shaderPackActive() ? " (shader pack on)" : " (no pack)"); any = true; }
		if (!any) sb.append("vanilla renderer");
		return sb.toString();
	}
}
