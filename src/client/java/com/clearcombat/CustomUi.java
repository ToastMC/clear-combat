package com.clearcombat;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Small drawing helpers that give extra screens the same look as the settings screen. */
final class CustomUi {
	static final int PANEL = 0xF2121820;
	static final int ROW_BG = 0xFF1A212A;
	static final int ROW_HOVER = 0xFF232C38;
	static final int TEXT = 0xFFE6EDF3;
	static final int MUTED = 0xFF8B98A5;
	static final int OFF = 0xFF3A4450;

	private CustomUi() {}

	static boolean hit(int mx, int my, int x, int y, int w, int h) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}

	static int accent() { return 0xFF000000 | ClearCombatClient.CONFIG.accent; }

	/** Rounded button; disabled ones are dimmed and ignore the hover. */
	static void button(GuiGraphicsExtractor g, Font font, int x, int y, int w, int h, String label, int mx, int my, boolean enabled, boolean primary) {
		boolean hov = enabled && hit(mx, my, x, y, w, h);
		int bg;
		if (!enabled) bg = SettingsScreen.ui(0xFF151B23);
		else if (primary) bg = hov ? lighten(accent(), 0.15f) : accent();
		else bg = hov ? SettingsScreen.ui(ROW_HOVER) : SettingsScreen.ui(ROW_BG);
		SettingsScreen.rr(g, x, y, w, h, 3, bg);
		int tc = !enabled ? 0xFF4A5461 : primary ? readableOn(accent()) : TEXT;
		g.text(font, label, x + (w - font.width(label)) / 2, y + (h - 8) / 2, tc, false);
	}

	/** Sliding switch like the settings screen. */
	static void toggle(GuiGraphicsExtractor g, int x, int y, boolean on) {
		SettingsScreen.rr(g, x, y, 28, 14, 7, on ? accent() : SettingsScreen.ui(OFF));
		int knob = on && luminance(accent()) > 0.7f ? 0xFF2A3340 : 0xFFFFFFFF;
		SettingsScreen.rr(g, on ? x + 15 : x + 2, y + 2, 11, 10, 5, knob);
	}

	static float luminance(int argb) {
		return ((argb >> 16 & 255) * 0.299f + (argb >> 8 & 255) * 0.587f + (argb & 255) * 0.114f) / 255f;
	}

	static int mix(int a, int b, float t) {
		int r = Math.round((a >> 16 & 255) * (1 - t) + (b >> 16 & 255) * t);
		int g = Math.round((a >> 8 & 255) * (1 - t) + (b >> 8 & 255) * t);
		int bl = Math.round((a & 255) * (1 - t) + (b & 255) * t);
		return 0xFF000000 | (r << 16) | (g << 8) | bl;
	}

	static int readableOn(int bg) { return luminance(bg) > 0.6f ? 0xFF111820 : 0xFFFFFFFF; }

	static int lighten(int argb, float t) {
		int r = argb >> 16 & 255, g = argb >> 8 & 255, b = argb & 255;
		r += (int) ((255 - r) * t); g += (int) ((255 - g) * t); b += (int) ((255 - b) * t);
		return 0xFF000000 | (r << 16) | (g << 8) | b;
	}

	/** One-line text input drawn in the custom style. Typing works like the settings search box. */
	static final class TextField {
		static boolean charEventsWork;
		static int pendingFallback;

		String value;
		final int max;
		final String hint;
		final boolean numeric;
		boolean focus;
		int x, y, w, h;

		TextField(String value, String hint, int max, boolean numeric) {
			this.value = value; this.hint = hint; this.max = max; this.numeric = numeric;
		}

		void place(int x, int y, int w, int h) { this.x = x; this.y = y; this.w = w; this.h = h; }

		void draw(GuiGraphicsExtractor g, Font font) {
			if (focus) SettingsScreen.rr(g, x - 1, y - 1, w + 2, h + 2, 4, accent());
			SettingsScreen.rr(g, x, y, w, h, 3, SettingsScreen.ui(focus ? 0xFF10161D : ROW_BG));
			String shown = value;
			while (shown.length() > 1 && font.width(shown) > w - 14) shown = shown.substring(1);
			int ty = y + (h - 8) / 2;
			if (value.isEmpty() && !focus) {
				g.text(font, hint, x + 6, ty, 0xFF55606C, false);
			} else {
				g.text(font, shown, x + 6, ty, TEXT, false);
				if (focus && (System.currentTimeMillis() / 500) % 2 == 0) g.fill(x + 6 + font.width(shown), ty - 1, x + 7 + font.width(shown), ty + 9, TEXT);
			}
		}

		boolean click(int mx, int my) {
			focus = hit(mx, my, x, y, w, h);
			return focus;
		}

		private boolean accept(int cp) {
			if (value.length() >= max) return false;
			if (numeric) return (cp >= '0' && cp <= '9') || (cp == '-' && value.isEmpty());
			return cp >= 32 && cp != 127 && cp != '|';
		}

		/** Backspace, plus a backup typing path until a real character event has been seen. */
		boolean key(int k) {
			if (!focus) return false;
			if (k == 8) {
				if (!value.isEmpty()) value = value.substring(0, value.length() - 1);
				return true;
			}
			if (!charEventsWork) {
				int ch = 0;
				if (k >= 97 && k <= 122) ch = k;
				else if (k >= 48 && k <= 57) ch = k;
				else if (k == 32 || k == 45) ch = k;
				if (ch != 0 && accept(ch)) {
					value += (char) ch;
					pendingFallback = ch;
					return true;
				}
			}
			return false;
		}

		boolean chr(int cp) {
			if (!focus) return false;
			charEventsWork = true;
			if (pendingFallback != 0) {
				int pf = pendingFallback;
				pendingFallback = 0;
				if (Character.toLowerCase(cp) == pf) return true;
			}
			if (accept(cp)) value += new String(Character.toChars(cp));
			return true;
		}
	}
}
