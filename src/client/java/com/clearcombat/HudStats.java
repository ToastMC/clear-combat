package com.clearcombat;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.Deque;

/** Small bits of live state: clicks per second, last hit distance, combo, activity tracking. */
public final class HudStats {
	private static final Deque<Long> LEFT = new ArrayDeque<>();
	private static final Deque<Long> RIGHT = new ArrayDeque<>();

	public static double lastHitDist = -1;
	public static int combo = 0;
	public static long lastHitAt = 0;

	/** Millisecond time of the last movement / click / key press (for fade-when-idle). */
	public static long lastActive = System.currentTimeMillis();
	private static double lx, ly, lz;
	private static float lyaw, lpitch;

	/** Round-trip time measured with our own ping requests (ms), -1 until the first answer. */
	public static volatile int pingMs = -1;
	public static volatile long pingAt = 0;
	private static int pingCountdown = 0;

	private HudStats() {}

	public static void onPong(long sentAt) {
		long rtt = net.minecraft.util.Util.getMillis() - sentAt;
		if (rtt >= 0 && rtt < 60000) { pingMs = (int) rtt; pingAt = System.currentTimeMillis(); }
	}

	/** Sends a ping request about every 2 seconds while the Ping row is shown on a multiplayer server. */
	private static void pingTick(Minecraft mc) {
		var conn = mc.getConnection();
		if (conn == null || mc.player == null || mc.hasSingleplayerServer() || !ClearCombatClient.CONFIG.on("ping")) {
			pingMs = -1;
			pingCountdown = 0;
			return;
		}
		if (pingCountdown-- > 0) return;
		pingCountdown = 40;
		conn.send(new net.minecraft.network.protocol.ping.ServerboundPingRequestPacket(net.minecraft.util.Util.getMillis()));
	}

	public static void tick(Minecraft mc) {
		pingTick(mc);
		long now = System.currentTimeMillis();
		boolean l = mc.options.keyAttack.isDown();
		boolean r = mc.options.keyUse.isDown();
		trim(LEFT, now);
		trim(RIGHT, now);

		if (mc.player != null) {
			var p = mc.player;
			boolean moved = Math.abs(p.getX() - lx) > 0.01 || Math.abs(p.getY() - ly) > 0.01 || Math.abs(p.getZ() - lz) > 0.01
					|| Math.abs(p.getYRot() - lyaw) > 0.5f || Math.abs(p.getXRot() - lpitch) > 0.5f;
			if (moved || l || r || mc.gui.screen() != null) lastActive = now;
			lx = p.getX(); ly = p.getY(); lz = p.getZ();
			lyaw = p.getYRot(); lpitch = p.getXRot();
		}
	}

	private static synchronized void trim(Deque<Long> q, long now) {
		while (!q.isEmpty() && now - q.peekFirst() > 1000) q.pollFirst();
	}

	/** Called from the mouse mixin for every real press. */
	public static synchronized void clickLeft() { LEFT.addLast(System.currentTimeMillis()); }
	public static synchronized void clickRight() { RIGHT.addLast(System.currentTimeMillis()); }

	public static synchronized int cpsLeft() { return LEFT.size(); }
	public static synchronized int cpsRight() { return RIGHT.size(); }

	/** Called when the local player attacks an entity. */
	public static void onAttack(Entity me, Entity target) {
		long now = System.currentTimeMillis();
		AABB b = target.getBoundingBox();
		Vec3 eye = me.getEyePosition();
		double cx = Math.max(b.minX, Math.min(eye.x, b.maxX));
		double cy = Math.max(b.minY, Math.min(eye.y, b.maxY));
		double cz = Math.max(b.minZ, Math.min(eye.z, b.maxZ));
		lastHitDist = eye.distanceTo(new Vec3(cx, cy, cz));
		combo = (now - lastHitAt < 2000) ? combo + 1 : 1;
		lastHitAt = now;
	}
}
