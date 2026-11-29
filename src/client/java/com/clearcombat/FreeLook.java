package com.clearcombat;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

/**
 * Freelook: while the key is held the camera swings around your character (third person, behind you) and the mouse
 * no longer turns the character. On release the view returns to where it was.
 */
public final class FreeLook {
	private static boolean active = false;
	private static float yaw, pitch;
	private static CameraType before = CameraType.FIRST_PERSON;

	private FreeLook() {}

	public static boolean active() { return active && ClearCombatClient.CONFIG.modEnabled; }
	public static float yaw() { return yaw; }
	public static float pitch() { return pitch; }

	public static void tick(Minecraft mc, boolean held) {
		boolean want = held && mc.player != null && mc.gui.screen() == null;
		if (want && !active) {
			active = true;
			yaw = mc.player.getYRot();
			pitch = mc.player.getXRot();
			before = mc.options.getCameraType();
			mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		} else if (!want && active) {
			active = false;
			mc.options.setCameraType(before);
		}
	}

	/** Mouse movement while active (same maths as vanilla's turn). */
	public static void turn(double dx, double dy) {
		yaw += (float) dx * 0.15f;
		pitch = Mth.clamp(pitch + (float) dy * 0.15f, -90f, 90f);
	}
}
