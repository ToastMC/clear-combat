package com.clearcombat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.Locale;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/** A colour picker in the settings style: hue / saturation / brightness sliders, a hex box and RGB / HSV / HSL / CMYK readouts. */
public class ColorPickerScreen extends Screen {
	private static final int PW = 300, PH = 268;

	private final Screen parent;
	private final String title;
	private final IntConsumer apply;
	private float hue, sat, val;
	private final CustomUi.TextField hex = new CustomUi.TextField("", "RRGGBB", 6, false);
	private int dragBar = -1;
	private int lastMx = -1, lastMy = -1;
	private long copiedAt = 0;
	private int px, py;

	public ColorPickerScreen(Screen parent, String title, IntSupplier current, IntConsumer apply) {
		super(Component.literal(title));
		this.parent = parent;
		this.title = title;
		this.apply = apply;
		setFromRgb(current.getAsInt() & 0xFFFFFF, true);
		hex.value = hexText();
	}

	// ------------------------------------------------------------ colour maths

	private static int hsvToRgb(float h, float s, float v) {
		h = ((h % 360f) + 360f) % 360f;
		float c = v * s, x = c * (1 - Math.abs((h / 60f) % 2 - 1)), m = v - c;
		float r, g, b;
		if (h < 60) { r = c; g = x; b = 0; }
		else if (h < 120) { r = x; g = c; b = 0; }
		else if (h < 180) { r = 0; g = c; b = x; }
		else if (h < 240) { r = 0; g = x; b = c; }
		else if (h < 300) { r = x; g = 0; b = c; }
		else { r = c; g = 0; b = x; }
		return (Math.round((r + m) * 255) << 16) | (Math.round((g + m) * 255) << 8) | Math.round((b + m) * 255);
	}

	private void setFromRgb(int rgb, boolean keepHueIfGrey) {
		float r = (rgb >> 16 & 255) / 255f, g = (rgb >> 8 & 255) / 255f, b = (rgb & 255) / 255f;
		float max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b)), d = max - min;
		float h;
		if (d == 0) h = hue;
		else if (max == r) h = 60f * (((g - b) / d) % 6f);
		else if (max == g) h = 60f * ((b - r) / d + 2f);
		else h = 60f * ((r - g) / d + 4f);
		if (h < 0) h += 360f;
		hue = (d == 0 && keepHueIfGrey) ? hue : h;
		sat = max == 0 ? 0f : d / max;
		val = max;
	}

	private int rgb() { return hsvToRgb(hue, sat, val); }

	private String hexText() { return String.format(Locale.ROOT, "%06X", rgb()); }

	private void changed(boolean fromHex) {
		if (!fromHex) hex.value = hexText();
		apply.accept(rgb());
	}

	// ------------------------------------------------------------ layout

	private int barX() { return px + 16; }
	private int barW() { return PW - 32; }
	private int barY(int i) { return py + 42 + i * 32; }

	@Override
	protected void init() {
		px = (this.width - PW) / 2;
		py = (this.height - PH) / 2;
		hex.place(px + 16 + 26, py + 146, 148, 20);
	}

	// ------------------------------------------------------------ drawing

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
		int a = Math.round(255f * ClearCombatClient.CONFIG.overlayDim);
		if (a > 0) g.fill(0, 0, this.width, this.height, a << 24);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
		lastMx = mx;
		lastMy = my;
		int accent = CustomUi.accent();
		SettingsScreen.rr(g, px - 1, py - 1, PW + 2, PH + 2, 6, SettingsScreen.ui(0x66000000));
		SettingsScreen.rr(g, px, py, PW, PH, 6, SettingsScreen.ui(CustomUi.PANEL));
		g.text(font, title, px + 16, py + 14, CustomUi.TEXT, false);
		g.fill(px + 16, py + 28, px + PW - 16, py + 29, 0x33FFFFFF);

		String[] names = {"HUE", "SATURATION", "BRIGHTNESS"};
		for (int i = 0; i < 3; i++) {
			g.text(font, names[i], barX(), barY(i) - 11, CustomUi.MUTED, false);
			drawBar(g, i);
		}

		// current colour + hex box
		int cur = 0xFF000000 | rgb();
		SettingsScreen.rr(g, px + 16, py + 146, 20, 20, 4, 0xFFFFFFFF);
		SettingsScreen.rr(g, px + 17, py + 147, 18, 18, 3, cur);
		g.text(font, "HEX", hex.x, hex.y - 11, CustomUi.MUTED, false);
		hex.draw(g, font);
		boolean fresh = System.currentTimeMillis() - copiedAt < 1200;
		CustomUi.button(g, font, px + PW - 16 - 112, py + 146, 54, 20, fresh ? "Copied" : "Copy", mx, my, true, false);
		CustomUi.button(g, font, px + PW - 16 - 54, py + 146, 54, 20, "Done", mx, my, true, true);

		// readouts
		int rgb = rgb();
		int r = rgb >> 16 & 255, gr = rgb >> 8 & 255, b = rgb & 255;
		float k = 1f - Math.max(r, Math.max(gr, b)) / 255f;
		float c = k >= 1f ? 0 : (1f - r / 255f - k) / (1f - k);
		float m = k >= 1f ? 0 : (1f - gr / 255f - k) / (1f - k);
		float y = k >= 1f ? 0 : (1f - b / 255f - k) / (1f - k);
		float max = Math.max(r, Math.max(gr, b)) / 255f, min = Math.min(r, Math.min(gr, b)) / 255f;
		float l = (max + min) / 2f;
		float sl = (max == min) ? 0f : (l > 0.5f ? (max - min) / (2f - max - min) : (max - min) / (max + min));
		String[][] boxes = {
				{"RGB", r + ", " + gr + ", " + b},
				{"HSV", Math.round(hue) + "°, " + Math.round(sat * 100) + "%, " + Math.round(val * 100) + "%"},
				{"CMYK", Math.round(c * 100) + "%, " + Math.round(m * 100) + "%, " + Math.round(y * 100) + "%, " + Math.round(k * 100) + "%"},
				{"HSL", Math.round(hue) + "°, " + Math.round(sl * 100) + "%, " + Math.round(l * 100) + "%"}};
		int bw = (PW - 32 - 8) / 2;
		for (int i = 0; i < 4; i++) {
			int bx = px + 16 + (i % 2) * (bw + 8), by = py + 184 + (i / 2) * 36;
			SettingsScreen.rr(g, bx, by, bw, 30, 4, SettingsScreen.ui(CustomUi.ROW_BG));
			g.text(font, boxes[i][0], bx + 8, by + 5, CustomUi.MUTED, false);
			g.text(font, boxes[i][1], bx + 8, by + 16, CustomUi.TEXT, false);
		}
		g.text(font, "Esc: back", px + 16, py + PH - 12, CustomUi.MUTED, false);
	}

	private void drawBar(GuiGraphicsExtractor g, int i) {
		int x = barX(), y = barY(i), w = barW(), h = 14;
		int step = 2;
		SettingsScreen.rr(g, x - 1, y - 1, w + 2, h + 2, 4, 0xFF0B0F14);
		for (int sx = 0; sx < w; sx += step) {
			float t = sx / (float) (w - 1);
			int col = i == 0 ? hsvToRgb(t * 360f, 1f, 1f) : i == 1 ? hsvToRgb(hue, t, Math.max(val, 0.0f)) : hsvToRgb(hue, sat, t);
			g.fill(x + sx, y, Math.min(x + w, x + sx + step), y + h, 0xFF000000 | col);
		}
		float f = i == 0 ? hue / 360f : i == 1 ? sat : val;
		int kx = x + Math.round(f * (w - 1));
		SettingsScreen.rr(g, kx - 4, y - 3, 8, h + 6, 4, 0xFFFFFFFF);
		SettingsScreen.rr(g, kx - 3, y - 2, 6, h + 4, 3, 0xFF000000 | rgb());
	}

	// ------------------------------------------------------------ input

	private void dragTo(int bar, int mx) {
		float t = Math.max(0f, Math.min(1f, (mx - barX()) / (float) (barW() - 1)));
		if (bar == 0) hue = t * 360f;
		else if (bar == 1) sat = t;
		else val = t;
		changed(false);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
		int mx = (int) e.x(), my = (int) e.y();
		if (lastMx >= 0 && (Math.abs(mx - lastMx) > 3 || Math.abs(my - lastMy) > 3)) { mx = lastMx; my = lastMy; }
		if (e.button() != 0 && e.button() != 1) return super.mouseClicked(e, doubleClick);
		for (int i = 0; i < 3; i++) {
			if (CustomUi.hit(mx, my, barX() - 4, barY(i) - 4, barW() + 8, 22)) {
				hex.focus = false;
				dragBar = i;
				dragTo(i, mx);
				return true;
			}
		}
		if (CustomUi.hit(mx, my, px + PW - 16 - 112, py + 146, 54, 20)) {
			Minecraft.getInstance().keyboardHandler.setClipboard("#" + hexText());
			copiedAt = System.currentTimeMillis();
			return true;
		}
		if (CustomUi.hit(mx, my, px + PW - 16 - 54, py + 146, 54, 20)) { this.onClose(); return true; }
		hex.click(mx, my);
		return true;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
		if (dragBar >= 0) { dragTo(dragBar, (int) e.x()); return true; }
		return super.mouseDragged(e, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent e) {
		if (dragBar >= 0) { dragBar = -1; return true; }
		return super.mouseReleased(e);
	}

	private void hexEdited() {
		String clean = hex.value.toUpperCase(Locale.ROOT).replaceAll("[^0-9A-F]", "");
		if (clean.length() > 6) clean = clean.substring(0, 6);
		hex.value = clean;
		if (clean.length() == 6) {
			setFromRgb(Integer.parseInt(clean, 16), true);
			changed(true);
		}
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		if (hex.focus && e.keycode() != 27) {
			if (hex.key(e.keycode())) { hexEdited(); return true; }
			return true;
		}
		return super.keyPressed(e);
	}

	@Override
	public boolean charTyped(CharacterEvent e) {
		if (hex.chr(e.codepoint())) { hexEdited(); return true; }
		return super.charTyped(e);
	}

	@Override
	public void onClose() {
		ClearCombatClient.CONFIG.save();
		Minecraft.getInstance().gui.setScreen(parent);
	}
}
