package com.clearcombat;

import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.world.item.ItemStack;

/** Draws a shulker box's contents as a tidy 9 x 3 grid inside the item tooltip. */
public final class ShulkerClientTooltip implements ClientTooltipComponent {
	private static final int CELL = 20;      // one slot including its spacing
	private static final int PAD = 5;
	private static final int GRID_H = CELL * 3;
	private static final int FOOT_GAP = 5;
	private static final int FOOT_H = 9 + 3 + 3; // text, gap, progress bar
	private final ShulkerTooltipData data;

	public ShulkerClientTooltip(ShulkerTooltipData data) { this.data = data; }

	private static final int HINT_H = 12; // controls line under the bar

	private int boxH(Font font) { return PAD + GRID_H + FOOT_GAP + FOOT_H + HINT_H + PAD; }

	@Override
	public int getHeight(Font font) { return boxH(font) + 2; }

	@Override
	public int getWidth(Font font) { return PAD * 2 + CELL * 9; }

	@Override
	public void extractImage(Font font, int x, int y, int width, int height, GuiGraphicsExtractor g) {
		int rgb = data.rgb();
		// tint, lightened so dark dyes stay readable
		int r = Math.min(255, ((rgb >> 16) & 255) + 50), gr = Math.min(255, ((rgb >> 8) & 255) + 50), b = Math.min(255, (rgb & 255) + 50);
		int rgbTint = (r << 16) | (gr << 8) | b;
		int tint = 0xFF000000 | rgbTint;
		int tintEdge = 0x77000000 | rgbTint;
		int w = getWidth(font);
		int h = boxH(font);

		// panel: dark body, thin tinted border, 2px tinted strip on top
		g.fill(x, y, x + w, y + h, 0xE6121420);
		g.fill(x, y, x + w, y + 1, tintEdge);
		g.fill(x, y + h - 1, x + w, y + h, tintEdge);
		g.fill(x, y, x + 1, y + h, tintEdge);
		g.fill(x + w - 1, y, x + w, y + h, tintEdge);
		g.fill(x + 1, y + 1, x + w - 1, y + 3, tint);

		int gx = x + PAD, gy = y + PAD;
		int items = 0, slotsUsed = 0;
		Minecraft mc = Minecraft.getInstance();
		double mouseX = mc.mouseHandler.getScaledXPos(mc.getWindow()), mouseY = mc.mouseHandler.getScaledYPos(mc.getWindow());
		int hoverIdx = -1;
		for (int i = 0; i < 27; i++) {
			int sx = gx + (i % 9) * CELL;
			int sy = gy + (i / 9) * CELL;
			int s = CELL - 2;
			ItemStack st = data.slots().get(i);
			// inset slot: dark body, darker top/left edge, lighter bottom/right edge
			g.fill(sx, sy, sx + s, sy + s, st.isEmpty() ? 0x55000000 : 0x88000000);
			g.fill(sx, sy, sx + s, sy + 1, 0x66000000);
			g.fill(sx, sy, sx + 1, sy + s, 0x66000000);
			g.fill(sx, sy + s - 1, sx + s, sy + s, 0x18FFFFFF);
			g.fill(sx + s - 1, sy, sx + s, sy + s, 0x18FFFFFF);
			if (st.isEmpty()) continue;
			slotsUsed++;
			items += st.getCount();
			g.item(st, sx + 1, sy + 1);
			g.itemDecorations(font, st, sx + 1, sy + 1);
			if (mouseX >= sx && mouseX < sx + s && mouseY >= sy && mouseY < sy + s) {
				hoverIdx = i;
				g.fill(sx, sy, sx + s, sy + s, 0x30FFFFFF); // soft highlight on the slot under the mouse
			}
		}

		int fy = gy + GRID_H + FOOT_GAP;
		String left = slotsUsed + " / 27 slots";
		String right = String.format(Locale.ROOT, "%,d items", items);
		g.text(font, left, gx, fy, 0xFFE4E8EE, false);
		g.text(font, right, x + w - PAD - font.width(right), fy, 0xFF9AA5B1, false);
		// slot usage bar
		int bx1 = gx, bx2 = x + w - PAD, by = fy + 9 + 3;
		g.fill(bx1, by, bx2, by + 3, 0x33FFFFFF);
		int fill = Math.round((bx2 - bx1) * slotsUsed / 27f);
		if (fill > 0) g.fill(bx1, by, bx1 + fill, by + 3, tint);

		// controls
		String hint = ClearCombatClient.CONFIG.lockTooltip ? "Hover a slot: item info    Ctrl: lock" : "Hover a slot: item info";
		g.text(font, hint, gx, by + 3 + 5, 0xFF6F7A87, false);

		if (hoverIdx >= 0) drawItemTip(g, font, mc, data.slots().get(hoverIdx), (int) mouseX, (int) mouseY);
	}

	/** The normal tooltip of an item inside the box, drawn next to the mouse (hover a slot to see it). */
	private static void drawItemTip(GuiGraphicsExtractor g, Font font, Minecraft mc, ItemStack st, int mx, int my) {
		if (mc.level == null || mc.player == null) return;
		List<Component> lines = st.getTooltipLines(Item.TooltipContext.of(mc.level), mc.player, TooltipFlag.NORMAL);
		if (lines.isEmpty()) return;
		int w = 0;
		for (Component c : lines) w = Math.max(w, font.width(c));
		int h = lines.size() * 10 + (lines.size() > 1 ? 2 : 0);
		int sw = mc.getWindow().getGuiScaledWidth(), sh = mc.getWindow().getGuiScaledHeight();
		int x = mx + 14, y = my - 14;
		if (x + w + 8 > sw) x = Math.max(2, mx - 14 - w - 8);
		if (y + h + 8 > sh) y = sh - h - 10;
		if (y < 2) y = 2;
		g.nextStratum(); // on top of the box's own tooltip
		g.fill(x, y, x + w + 8, y + h + 8, 0xF0100010);
		g.fill(x, y, x + w + 8, y + 1, 0xFF3C2A6B);
		g.fill(x, y + h + 7, x + w + 8, y + h + 8, 0xFF3C2A6B);
		g.fill(x, y, x + 1, y + h + 8, 0xFF3C2A6B);
		g.fill(x + w + 7, y, x + w + 8, y + h + 8, 0xFF3C2A6B);
		int ty = y + 4;
		for (int k = 0; k < lines.size(); k++) {
			g.text(font, lines.get(k), x + 4, ty, 0xFFFFFFFF, true);
			ty += k == 0 ? 12 : 10;
		}
	}
}
