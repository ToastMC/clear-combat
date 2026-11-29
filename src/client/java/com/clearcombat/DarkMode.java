package com.clearcombat;

import com.mojang.blaze3d.platform.NativeImage;

/** Dark menus: recolours the light-grey vanilla GUI textures while they load (applied on every resource reload). */
public final class DarkMode {
	private DarkMode() {}

	/** Sprite names (inside the GUI atlas) that make up menus and containers. HUD sprites are left alone. */
	private static final String[] SPRITE_PREFIXES = {
			"container/", "widget/", "popup/", "tab/", "recipe_book/", "advancements/"};
	/** Full-size menu backgrounds that are loaded as their own textures. */
	private static final String[] TEXTURE_PREFIXES = {
			"textures/gui/container/", "textures/gui/advancements/"}; // not the book: its text is black, so a dark page is unreadable

	/** The hotbar frame (including the selected-slot box). */
	private static final String[] HUD_SPRITES = {"hud/hotbar", "hud/hotbar_selection", "hud/hotbar_offhand_left", "hud/hotbar_offhand_right"};

	public static boolean isHudSprite(String path) {
		for (String p : HUD_SPRITES) if (path.equals(p)) return true;
		return false;
	}

	public static boolean isMenuSprite(String path) {
		for (String p : SPRITE_PREFIXES) if (path.startsWith(p)) return true;
		return false;
	}

	public static boolean isMenuTexture(String path) {
		for (String p : TEXTURE_PREFIXES) if (path.startsWith(p)) return true;
		return false;
	}

	private static final String[] OTHER_HINTS = {"gui", "container", "widget", "screen", "background", "button", "panel", "menu", "window", "tab"};

	/**
	 * Other mods' menus: only textures whose name says "menu-like" AND that really are mostly light-grey panels
	 * (so white icons, logos and coloured art are not touched).
	 */
	public static boolean looksLikeOtherModPanel(String path, NativeImage img) {
		boolean hint = false;
		for (String h : OTHER_HINTS) if (path.contains(h)) { hint = true; break; }
		if (!hint || path.contains("icon") || path.contains("logo") || path.contains("cursor")) return false;
		int w = img.getWidth(), h = img.getHeight();
		if (w < 8 || h < 8) return false;
		long lum = 0; int opaque = 0, grey = 0;
		int stepX = Math.max(1, w / 32), stepY = Math.max(1, h / 32);
		for (int y = 0; y < h; y += stepY) {
			for (int x = 0; x < w; x += stepX) {
				int p = img.getPixel(x, y);
				if ((p >>> 24) < 200) continue;
				int r = (p >> 16) & 255, g = (p >> 8) & 255, b = p & 255;
				opaque++;
				lum += (r + g + b) / 3;
				if (Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b)) <= 28) grey++;
			}
		}
		if (opaque < 16) return false;
		long avg = lum / opaque;
		return grey * 10L >= opaque * 8L && avg >= 100 && avg <= 235;
	}

	/** Greys get dark, coloured pixels (icons, tabs, bars) only dim a little, transparency is kept. */
	public static void recolor(NativeImage img) { recolor(img, false); }

	/** forceGrey: darken every pixel by the same amount (used for the hotbar, where mixed factors showed up as speckles). */
	public static void recolor(NativeImage img, boolean forceGrey) {
		int w = img.getWidth(), h = img.getHeight();
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				int p = img.getPixel(x, y);
				int a = p >>> 24;
				if (a == 0) continue;
				int r = (p >> 16) & 255, g = (p >> 8) & 255, b = p & 255;
				int spread = Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b));
				// smooth blend instead of a hard cut, so slightly noisy greys don't turn into speckles
				float t = forceGrey ? 0f : Math.min(1f, Math.max(0f, (spread - 20) / 50f));
				float f = 0.30f + (0.88f - 0.30f) * t;
				r = Math.round(r * f);
				g = Math.round(g * f);
				b = Math.round(b * f);
				img.setPixel(x, y, (a << 24) | (r << 16) | (g << 8) | b);
			}
		}
	}

	/** Menu labels are dark grey on light panels; on dark panels they need to be light. */
	public static int text(int argb) {
		if (!ClearCombatClient.CONFIG.modEnabled || !ClearCombatClient.CONFIG.darkMode) return argb;
		int rgb = argb & 0xFFFFFF;
		if (rgb == 0x404040 || rgb == 0x373737) return (argb & 0xFF000000) | 0xA8A8A8;
		return argb;
	}
}
