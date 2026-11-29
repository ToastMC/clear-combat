package com.clearcombat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Pick the items that get their own counter: a searchable grid of every item, click to add or remove. */
public class ItemPickerScreen extends Screen {
	private static final int PW = 372, PH = 300, CELL = 20, COLS = 17, ROWS = 9;
	private static List<Entry> all;

	private record Entry(Item item, String name, String id, ItemStack stack) {}

	private final Screen parent;
	private final CustomUi.TextField search = new CustomUi.TextField("", "Search items...", 32, false);
	private List<Entry> shown = new ArrayList<>();
	private String lastQuery = null;
	private int scrollRow = 0;
	private int px, py;
	private int lastMx = -1, lastMy = -1;

	public ItemPickerScreen(Screen parent) {
		super(Component.literal("Item counters"));
		this.parent = parent;
		search.focus = true;
		if (all == null) {
			all = new ArrayList<>();
			for (Item it : BuiltInRegistries.ITEM) {
				if (it == Items.AIR) continue;
				ItemStack st = new ItemStack(it);
				all.add(new Entry(it, st.getHoverName().getString(), BuiltInRegistries.ITEM.getKey(it).getPath(), st));
			}
		}
	}

	private int gridX() { return px + (PW - COLS * CELL) / 2; }
	private int gridY() { return py + 68; }

	@Override
	protected void init() {
		px = (this.width - PW) / 2;
		py = (this.height - PH) / 2;
		search.place(px + 16, py + 38, PW - 32, 20);
	}

	private void refilter() {
		String q = search.value.trim().toLowerCase(Locale.ROOT);
		if (q.equals(lastQuery)) return;
		lastQuery = q;
		String qid = q.replace(' ', '_');
		shown = new ArrayList<>();
		for (Entry e : all) {
			if (q.isEmpty() || e.name.toLowerCase(Locale.ROOT).contains(q) || e.id.contains(qid)) shown.add(e);
		}
		scrollRow = 0;
	}

	private int maxScroll() { return Math.max(0, (shown.size() + COLS - 1) / COLS - ROWS); }

	private boolean selected(Item it) {
		return ClearCombatClient.CONFIG.customCounters.contains(BuiltInRegistries.ITEM.getKey(it).toString());
	}

	private void toggle(Item it) {
		HudConfig c = ClearCombatClient.CONFIG;
		String id = BuiltInRegistries.ITEM.getKey(it).toString();
		if (!c.customCounters.remove(id) && c.customCounters.size() < HudConfig.MAX_CUSTOM) c.customCounters.add(id);
		c.save();
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
		int a = Math.round(255f * ClearCombatClient.CONFIG.overlayDim);
		if (a > 0) g.fill(0, 0, this.width, this.height, a << 24);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
		lastMx = mx;
		lastMy = my;
		refilter();
		int accent = CustomUi.accent();
		SettingsScreen.rr(g, px - 1, py - 1, PW + 2, PH + 2, 6, SettingsScreen.ui(0x66000000));
		SettingsScreen.rr(g, px, py, PW, PH, 6, SettingsScreen.ui(CustomUi.PANEL));
		g.text(font, "Item counters", px + 16, py + 14, CustomUi.TEXT, false);
		String n = ClearCombatClient.CONFIG.customCounters.size() + " / " + HudConfig.MAX_CUSTOM + " selected";
		g.text(font, n, px + PW - 16 - font.width(n), py + 14, CustomUi.MUTED, false);
		search.draw(g, font);

		int gx = gridX(), gy = gridY();
		Entry hover = null;
		for (int r = 0; r < ROWS; r++) {
			for (int c = 0; c < COLS; c++) {
				int i = (scrollRow + r) * COLS + c;
				if (i >= shown.size()) break;
				Entry e = shown.get(i);
				int cx = gx + c * CELL, cy = gy + r * CELL;
				boolean sel = selected(e.item), hov = CustomUi.hit(mx, my, cx, cy, CELL, CELL);
				if (hov) hover = e;
				if (sel) SettingsScreen.rr(g, cx, cy, CELL - 1, CELL - 1, 3, (accent & 0xFFFFFF) | 0x66000000);
				else if (hov) SettingsScreen.rr(g, cx, cy, CELL - 1, CELL - 1, 3, SettingsScreen.ui(CustomUi.ROW_HOVER));
				if (sel) SettingsScreen.rr(g, cx, cy + CELL - 3, CELL - 1, 2, 1, accent);
				g.item(e.stack, cx + 2, cy + 2);
			}
		}
		if (shown.isEmpty()) g.text(font, "No items match", gx + 4, gy + 6, CustomUi.MUTED, false);
		// scrollbar
		int total = (shown.size() + COLS - 1) / COLS;
		if (total > ROWS) {
			int trackH = ROWS * CELL;
			int bh = Math.max(14, trackH * ROWS / total);
			int by = gy + (trackH - bh) * scrollRow / Math.max(1, maxScroll());
			SettingsScreen.rr(g, px + PW - 12, by, 4, bh, 2, SettingsScreen.ui(0xFF3A4450));
		}

		String info = hover == null ? "Click an item to add or remove its counter" : hover.name + (selected(hover.item) ? "  (selected)" : "");
		g.text(font, info, px + 16, py + PH - 36, hover == null ? CustomUi.MUTED : CustomUi.TEXT, false);
		CustomUi.button(g, font, px + PW - 16 - 54, py + PH - 40, 54, 20, "Done", mx, my, true, true);
		g.text(font, "Esc: back", px + 16, py + PH - 16, CustomUi.MUTED, false);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
		int mx = (int) e.x(), my = (int) e.y();
		if (lastMx >= 0 && (Math.abs(mx - lastMx) > 3 || Math.abs(my - lastMy) > 3)) { mx = lastMx; my = lastMy; }
		if (e.button() != 0 && e.button() != 1) return super.mouseClicked(e, doubleClick);
		if (CustomUi.hit(mx, my, px + PW - 16 - 54, py + PH - 40, 54, 20)) { this.onClose(); return true; }
		if (search.click(mx, my)) return true;
		int gx = gridX(), gy = gridY();
		if (CustomUi.hit(mx, my, gx, gy, COLS * CELL, ROWS * CELL)) {
			int c = (mx - gx) / CELL, r = (my - gy) / CELL;
			int i = (scrollRow + r) * COLS + c;
			if (i >= 0 && i < shown.size()) toggle(shown.get(i).item);
		}
		return true;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		scrollRow = Math.max(0, Math.min(maxScroll(), scrollRow - (int) Math.signum(scrollY)));
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		if (search.focus && e.keycode() != 27) {
			search.key(e.keycode());
			return true;
		}
		return super.keyPressed(e);
	}

	@Override
	public boolean charTyped(CharacterEvent e) {
		if (search.chr(e.codepoint())) return true;
		return super.charTyped(e);
	}

	@Override
	public void onClose() {
		ClearCombatClient.CONFIG.save();
		if (parent instanceof SettingsScreen s) s.refreshCounters();
		Minecraft.getInstance().gui.setScreen(parent);
	}
}
