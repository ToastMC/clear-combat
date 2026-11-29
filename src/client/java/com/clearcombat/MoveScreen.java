package com.clearcombat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Drag the HUD panels where you want them. R resets, Esc saves and goes back. */
public class MoveScreen extends Screen {
	private HudRenderer.Layout layout;
	private HudRenderer.Panel dragging;
	private float grabX, grabY;
	private int lastMx = -1, lastMy = -1;

	public MoveScreen() { super(Component.literal("Move panels")); }

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
		g.fill(0, 0, this.width, this.height, 0x55000000);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
		lastMx = mx;
		lastMy = my;
		HudConfig cfg = ClearCombatClient.CONFIG;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		layout = HudRenderer.INSTANCE.layout(mc, cfg);
		float s = layout.s();

		if (dragging != null) {
			// find the live copy of the panel being dragged and follow the cursor
			for (HudRenderer.Panel p : layout.panels()) {
				if (!p.id.equals(dragging.id)) continue;
				float vx = mx / s - grabX, vy = my / s - grabY;
				vx = Math.max(0, Math.min(layout.vw() - p.w, vx));
				vy = Math.max(0, Math.min(layout.vh() - p.h, vy));
				cfg.positions.put(p.id, new float[] {vx / layout.vw(), vy / layout.vh()});
				p.x = Math.round(vx);
				p.y = Math.round(vy);
			}
		}

		int accent = 0xFF000000 | cfg.accent;
		g.pose().pushMatrix();
		g.pose().scale(s, s);
		for (HudRenderer.Panel p : layout.panels()) {
			p.paint(g);
			boolean hot = p == hit(mx, my) || (dragging != null && dragging.id.equals(p.id));
			g.outline(p.x - 1, p.y - 1, p.w + 2, p.h + 2, hot ? accent : 0x88FFFFFF);
		}
		g.pose().popMatrix();

		String msg = layout.panels().isEmpty()
				? "No panels to move. Turn on some HUD modules first. Esc: back"
				: "Drag a panel to move it    R: reset positions    Esc: save and go back";
		g.text(this.font, msg, (this.width - this.font.width(msg)) / 2, this.height - 20, 0xFFE6EDF3, true);
	}

	private HudRenderer.Panel hit(int mx, int my) {
		if (layout == null) return null;
		float s = layout.s();
		float vx = mx / s, vy = my / s;
		HudRenderer.Panel found = null;
		for (HudRenderer.Panel p : layout.panels()) {
			if (vx >= p.x && vx < p.x + p.w && vy >= p.y && vy < p.y + p.h) found = p; // last drawn = on top
		}
		return found;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
		if (e.button() != 0 && e.button() != 1) return super.mouseClicked(e, doubleClick);
		HudRenderer.Panel p = hit(lastMx, lastMy);
		if (p != null) {
			dragging = p;
			grabX = lastMx / layout.s() - p.x;
			grabY = lastMy / layout.s() - p.y;
			return true;
		}
		return super.mouseClicked(e, doubleClick);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent e) {
		if (dragging != null) {
			dragging = null;
			ClearCombatClient.CONFIG.save();
			return true;
		}
		return super.mouseReleased(e);
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		int k = e.keycode();
		if (k == 114) { // r
			ClearCombatClient.CONFIG.positions.clear();
			ClearCombatClient.CONFIG.save();
			return true;
		}
		return super.keyPressed(e);
	}

	@Override
	public void onClose() {
		ClearCombatClient.CONFIG.save();
		Minecraft.getInstance().gui.setScreen(new SettingsScreen());
	}
}
