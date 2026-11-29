package com.clearcombat;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Draws the HUD as a few movable panels: stats, armor icons and a compass bar. */
public final class HudRenderer {
	public static final HudRenderer INSTANCE = new HudRenderer();

	private int PAD = 5;
	private int ROW = 11;
	private static final int MARGIN = 6;
	private static int RED = 0xFFF87171;
	private static int AMBER = 0xFFF0B429;
	private static int GOOD = 0xFF4ADE80;
	private static final DateTimeFormatter TIME_24 = DateTimeFormatter.ofPattern("HH:mm");
	private static final DateTimeFormatter TIME_12 = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);
	private static final long SESSION_START = System.currentTimeMillis();
	private static final java.util.regex.Pattern PING_TEXT = java.util.regex.Pattern.compile("(\\d{1,4})\\s*ms", java.util.regex.Pattern.CASE_INSENSITIVE);
	private static final String[] DIR8 = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};

	private int panelBg = 0x99101418;
	private float fade = 1f;
	private boolean adaptive = false;
	/** Smoothed guess of how bright the scene behind the HUD is (0 dark .. 1 bright). */
	private float sceneLum = 0.6f;
	private HitResult farPick;
	private int pickTick;

	record Row(String label, String value, int color) {
		Row(String label, String value) { this(label, value, 0); }
	}

	public interface Painter { void paint(GuiGraphicsExtractor g, Panel p); }

	public static final class Panel {
		public final String id;
		public int x, y, w, h;
		final Painter painter;
		Panel(String id, int w, int h, Painter painter) { this.id = id; this.w = w; this.h = h; this.painter = painter; }
		public void paint(GuiGraphicsExtractor g) { painter.paint(g, this); }
	}

	public record Layout(List<Panel> panels, float s, int vw, int vh) {}

	public void draw(GuiGraphicsExtractor g, DeltaTracker delta) {
		HudConfig cfg = ClearCombatClient.CONFIG;
		Minecraft mc = Minecraft.getInstance();
		if (!cfg.modEnabled || !cfg.enabled || mc.player == null) return;
		// Hide while the vanilla F3 debug screen is open.
		if (mc.debugEntries.isOverlayVisible()) return;
		if (mc.gui.screen() instanceof MoveScreen) { fade = 1f; return; } // that screen draws the panels itself
		if (cfg.hideInMenus && mc.gui.screen() != null && !(mc.gui.screen() instanceof ChatScreen) && !(mc.gui.screen() instanceof SettingsScreen)) return;
		if (cfg.hideSpectate && mc.getCameraEntity() != null && mc.getCameraEntity() != mc.player) return;

		float target = (cfg.fadeIdle && System.currentTimeMillis() - HudStats.lastActive > 4000L) ? 0.25f : 1f;
		fade += (target - fade) * 0.08f;

		if (System.currentTimeMillis() - FlightSpeed.changedAt < 1500L) {
			String msg = "Flight speed " + String.format(Locale.ROOT, "%.2f", cfg.flightMult).replaceAll("0+$", "").replaceAll("\\.$", "") + "x";
			int mw = mc.getWindow().getGuiScaledWidth(), mh = mc.getWindow().getGuiScaledHeight();
			g.text(mc.font, msg, (mw - mc.font.width(msg)) / 2, mh - 66, 0xFFFFFFFF, true);
		}

		if (cfg.on("satoverlay")) drawSaturation(g, mc);

		Layout lay = layout(mc, cfg);
		g.pose().pushMatrix();
		g.pose().scale(lay.s(), lay.s());
		for (Panel p : lay.panels()) p.paint(g);
		g.pose().popMatrix();
	}

	/** Golden outline over the hunger icons: one full icon per 2 points of saturation, a half icon for an odd point. */
	private void drawSaturation(GuiGraphicsExtractor g, Minecraft mc) {
		LocalPlayer p = mc.player;
		if (p.isCreative() || p.isSpectator() || p.getVehicle() instanceof LivingEntity) return;
		float sat = Math.min(20f, p.getFoodData().getSaturationLevel());
		if (sat < 1f) return;
		int w = mc.getWindow().getGuiScaledWidth(), h = mc.getWindow().getGuiScaledHeight();
		int y = h - 39;
		int gold = 0xFFFFC21A;
		int n = Math.min(10, (int) Math.ceil(sat / 2f));
		// recolour the icon's black outline: a full icon for 2 points of saturation, the left half for an odd point
		for (int i = 0; i < n; i++) {
			int x = w / 2 + 91 - i * 8 - 9;
			boolean half = sat - i * 2 < 2f;
			int lim = half ? 5 : 9; // a half icon only gets its left columns
			for (int r = 0; r < OUTLINE.length; r++) {
				String row = OUTLINE[r];
				// one fill per run of outline pixels instead of one per pixel (same pixels, far fewer draw calls)
				int c = 0;
				while (c < lim) {
					if (row.charAt(c) != '#') { c++; continue; }
					int c0 = c;
					while (c < lim && row.charAt(c) == '#') c++;
					g.fill(x + c0, y + r, x + c, y + r + 1, gold);
				}
			}
		}
	}

	/** The black outline pixels of the vanilla hunger icon (9 x 9). */
	private static final String[] OUTLINE = {
		"..##.....",
		".#..#....",
		"#....#...",
		"#.....#..",
		".#....#..",
		"..#...#..",
		"...###.##",
		"......#.#",
		"......##."};

	/** Builds every visible panel with its final position, in virtual (scaled) coordinates. */
	public Layout layout(Minecraft mc, HudConfig cfg) {
		LocalPlayer p = mc.player;
		Font font = mc.font;
		adaptive = cfg.adaptiveText && cfg.hudClearness >= 0.8f;
		if (adaptive) updateSceneLum(mc);
		panelBg = fa((Math.round(255f * (1f - cfg.hudClearness)) << 24) | (cfg.panelColor & 0xFFFFFF));
		PAD = cfg.panelPad;
		ROW = cfg.rowSpacing;
		RED = 0xFF000000 | cfg.colorBad;
		AMBER = 0xFF000000 | cfg.colorWarn;
		GOOD = 0xFF000000 | cfg.colorGood;
		int accent = fa(0xFF000000 | cfg.accent);
		int sw = mc.getWindow().getGuiScaledWidth();
		int sh = mc.getWindow().getGuiScaledHeight();
		// Snap so every font pixel lands on a whole number of screen pixels (fractional scales blur/distort text).
		double guiScale = mc.getWindow().getGuiScale();
		double effective = Math.max(1.0, Math.round(guiScale * cfg.scale));
		float s = (float) (effective / guiScale);
		int vw = Math.round(sw / s);
		int vh = Math.round(sh / s);

		List<Panel> list = new ArrayList<>();
		int labelCol = fa(0xFF000000 | cfg.labelColor);
		int valueCol = fa(0xFF000000 | cfg.valueColor);
		boolean shadow = cfg.textShadow;

		List<Row> rows = buildRows(mc, p, cfg);
		if (!rows.isEmpty()) {
			int labelW = 0, valueW = 0;
			for (Row r : rows) {
				labelW = Math.max(labelW, font.width(r.label()));
				valueW = Math.max(valueW, font.width(r.value()));
			}
			final int lw = labelW;
			int w = PAD * 2 + 3 + labelW + 8 + valueW;
			int h = PAD * 2 + rows.size() * ROW - 2;
			list.add(new Panel("stats", w, h, (g, pn) -> {
				chrome(g, pn, accent);
				int ty = pn.y + PAD;
				for (Row r : rows) {
					t(g, font, r.label(), pn.x + PAD + 3, ty, labelCol, shadow);
					t(g, font, r.value(), pn.x + PAD + 3 + lw + 8, ty, r.color() != 0 ? fa(r.color()) : valueCol, shadow);
					ty += ROW;
				}
			}));
		}

		if (cfg.on("effects")) {
			List<Row> fx = new ArrayList<>();
			for (MobEffectInstance e : p.getActiveEffects()) {
				if (fx.size() >= 8) break;
				String nm = e.getEffect().value().getDisplayName().getString();
				if (e.getAmplifier() > 0) nm += " " + roman(e.getAmplifier() + 1);
				boolean inf = e.isInfiniteDuration();
				fx.add(new Row(nm, inf ? "inf" : formatDuration(e.getDuration() * 50L), !inf && e.getDuration() < 200 ? RED : 0));
			}
			if (!fx.isEmpty()) {
				int lw = 0, vw2 = 0;
				for (Row r : fx) { lw = Math.max(lw, font.width(r.label())); vw2 = Math.max(vw2, font.width(r.value())); }
				final int flw = lw;
				list.add(new Panel("effects", PAD * 2 + 3 + lw + 8 + vw2, PAD * 2 + fx.size() * ROW - 2, (g, pn) -> {
					chrome(g, pn, accent);
					int ty = pn.y + PAD;
					for (Row r : fx) {
						t(g, font, r.label(), pn.x + PAD + 3, ty, labelCol, shadow);
						t(g, font, r.value(), pn.x + PAD + 3 + flw + 8, ty, r.color() != 0 ? fa(r.color()) : valueCol, shadow);
						ty += ROW;
					}
				}));
			}
		}

		if (cfg.on("armoricons")) {
			final int slotW = Math.max(18, Math.round(font.width("100%") * 0.75f) + 3); // just wide enough for the small percentage
			final int slotGap = 0;
			list.add(new Panel("armor", slotW * 5 + slotGap * 4, 18 + 10, (g, pn) -> {
				EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
				for (int i = 0; i < 5; i++) {
					int ix = pn.x + i * (slotW + slotGap);
					if (cfg.itemBoxes) g.fill(ix, pn.y, ix + slotW, pn.y + 18 + 10, panelBg);
					ItemStack st = i < 4 ? p.getItemBySlot(slots[i]) : p.getOffhandItem();
					if (st.isEmpty()) continue;
					int cx = ix + (slotW - 16) / 2;
					g.item(st, cx, pn.y + 1);
					g.itemDecorations(font, st, cx, pn.y + 1);
					if (st.isDamageableItem()) {
						int pct = (st.getMaxDamage() - st.getDamageValue()) * 100 / st.getMaxDamage();
						String t = pct + "%";
						int col = pct > 50 ? GOOD : (pct > 25 ? AMBER : RED);
						if (cfg.armorWarn && i < 4 && pct <= cfg.armorWarnPct) {
							// nearly broken: the slot pulses red
							float pulse = 0.5f + 0.5f * (float) Math.sin(System.currentTimeMillis() / 140.0);
							g.fill(ix, pn.y, ix + slotW, pn.y + 18 + 10, ((int) (0x20 + 0x50 * pulse) << 24) | 0xFF2020);
							col = RED;
						}
						float ps = 0.75f; // smaller text so the percentages don't crowd each other
						g.pose().pushMatrix();
						g.pose().translate(ix + (slotW - font.width(t) * ps) / 2f, pn.y + 19.5f);
						g.pose().scale(ps, ps);
						t(g, font, t, 0, 0, fa(col), shadow);
						g.pose().popMatrix();
					}
				}
			}));
		}

		if (cfg.on("movetag")) {
			final List<String> tags = new ArrayList<>();
			if (mc.options.toggleSprint().get() && p.isSprinting()) tags.add("Sprint (toggled)");
			if (mc.options.toggleCrouch().get() && p.isShiftKeyDown()) tags.add("Sneak (toggled)");
			if (tags.isEmpty() && mc.gui.screen() instanceof MoveScreen) tags.add("Sprint (toggled)");
			if (!tags.isEmpty()) {
				int tw = 0;
				for (String tg : tags) tw = Math.max(tw, font.width(tg));
				final int rowH2 = 12;
				list.add(new Panel("movetag", tw + 10, tags.size() * rowH2, (g, pn) -> {
					for (int i = 0; i < tags.size(); i++) {
						int ry = pn.y + i * rowH2;
						if (cfg.itemBoxes) g.fill(pn.x, ry, pn.x + pn.w, ry + rowH2 - 1, panelBg);
						t(g, font, tags.get(i), pn.x + 5, ry + 2, valueCol, shadow);
					}
				}));
			}
		}

		if (cfg.on("potiontypes")) {
			java.util.Map<String, ItemStack> icons = new java.util.LinkedHashMap<>();
			java.util.Map<String, Integer> counts = new java.util.HashMap<>();
			Inventory pinv = p.getInventory();
			for (int i = 0; i < pinv.getContainerSize(); i++) {
				ItemStack st = pinv.getItem(i);
				if (st.isEmpty()) continue;
				Item it = st.getItem();
				if (it != Items.POTION && it != Items.SPLASH_POTION && it != Items.LINGERING_POTION) continue;
				String key = String.valueOf(st.get(DataComponents.POTION_CONTENTS)); // same potion counts together, whatever the bottle type
				icons.putIfAbsent(key, st);
				counts.merge(key, st.getCount(), Integer::sum);
			}
			if (!icons.isEmpty()) {
				List<String> keys = new ArrayList<>(icons.keySet());
				keys.sort((a, b) -> counts.get(b) - counts.get(a));
				if (keys.size() > 6) keys = keys.subList(0, 6);
				final List<String> shown = keys;
				final java.util.Map<String, String> names = new java.util.HashMap<>();
				int nameW = 0, countW = 0;
				for (String k : shown) {
					String nm = icons.get(k).getHoverName().getString()
							.replace("Splash Potion of ", "").replace("Lingering Potion of ", "").replace("Potion of ", "")
							.replace("Splash ", "").replace("Lingering ", "");
					names.put(k, nm);
					nameW = Math.max(nameW, font.width(nm));
					countW = Math.max(countW, font.width("x" + counts.get(k)));
				}
				final int nw = nameW, cw = countW;
				list.add(new Panel("potiontypes", 4 + 16 + 4 + nw + 8 + cw + 4, shown.size() * 18, (g, pn) -> {
					int ty = pn.y;
					for (String k : shown) {
						if (cfg.itemBoxes) g.fill(pn.x, ty, pn.x + pn.w, ty + 17, panelBg);
						g.item(icons.get(k), pn.x + 4, ty + 1);
						t(g, font, names.get(k), pn.x + 4 + 16 + 4, ty + 5, labelCol, shadow);
						String c = "x" + counts.get(k);
						t(g, font, c, pn.x + pn.w - 4 - font.width(c), ty + 5, valueCol, shadow);
						ty += 18;
					}
				}));
			}
		}

		java.util.Map<String, Integer> cntDx = new java.util.HashMap<>();
		int cntTotal = 0;
		{
			// only the counters the player added themselves ("cnt_x0", "cnt_x1" ...)
			List<String> idList = new ArrayList<>();
			List<Item[]> kindList = new ArrayList<>();
			for (int ci = 0; ci < cfg.customCounters.size(); ci++) {
				var rid = net.minecraft.resources.Identifier.tryParse(cfg.customCounters.get(ci));
				Item it = rid == null ? Items.AIR : net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(rid).orElse(Items.AIR);
				if (it == Items.AIR) continue;
				idList.add("cnt_x" + ci);
				kindList.add(new Item[]{it});
			}
			String[] ids = idList.toArray(new String[0]);
			Item[][] kinds = kindList.toArray(new Item[0][]);
			for (int i = 0; i < ids.length; i++) {
				final Item icon = kinds[i][0];
				final int cnt = count(p, kinds[i]);
				if (cnt == 0 && cfg.cntHideZero && !(mc.gui.screen() instanceof MoveScreen)) continue;
				final String txt = cfg.cntFormat == 1 ? "x" + cnt : (cfg.cntFormat == 2 ? String.valueOf(cnt) : cnt + "x");
				final boolean low = cfg.cntLow && cnt <= cfg.cntLowAt;
				int bw = 4 + 16 + 5 + font.width(txt) + 5;
				cntDx.put(ids[i], cntTotal);
				cntTotal += bw + cfg.cntGap;
				list.add(new Panel(ids[i], bw, 22, (g, pn) -> {
					if (cfg.itemBoxes) g.fill(pn.x, pn.y, pn.x + pn.w, pn.y + 22, panelBg);
					g.item(new ItemStack(icon), pn.x + 4, pn.y + 3);
					t(g, font, txt, pn.x + 4 + 16 + 5, pn.y + 7, cnt == 0 ? fa(RED) : (low ? fa(AMBER) : valueCol), shadow);
				}));
			}
			if (cntTotal > 0) cntTotal -= cfg.cntGap;
		}

		if (cfg.on("compass")) {
			list.add(new Panel("compass", cfg.compassWidth, 14, (g, pn) -> drawCompass(g, p, cfg, font, pn, accent, labelCol, valueCol, shadow)));
		}

		boolean right = cfg.corner.endsWith("right");
		boolean bottom = cfg.corner.startsWith("bottom");
		int cursor = bottom ? vh - MARGIN : MARGIN;
		// extra heart rows (golden apple absorption, more max health) push the armor bar up: stay above them
		int lift = 0;
		if (mc.player != null) {
			int heartRows = (int) Math.ceil((mc.player.getMaxHealth() + mc.player.getAbsorptionAmount()) / 20.0);
			if (heartRows > 1) lift = (heartRows - 1) * Math.max(10 - (heartRows - 2), 3);
		}
		for (Panel pn : list) {
			float[] pos = cfg.positions.get(pn.id);
			if (pos != null) {
				pn.x = Math.max(0, Math.min(vw - pn.w, Math.round(pos[0] * vw)));
				pn.y = Math.max(0, Math.min(vh - pn.h, Math.round(pos[1] * vh)));
			} else if (pn.id.equals("armor")) {
				// right of the hotbar; the hotbar never scales, so work out the spot in real GUI pixels
				pn.x = cfg.armorLeft ? Math.round((sw / 2 - 91 - 32) / s) - pn.w : Math.round((sw / 2 + 91 + 8) / s);
				pn.y = Math.round((sh - 2) / s) - pn.h;
			} else if (pn.id.equals("potiontypes")) {
				pn.x = vw - MARGIN - pn.w;           // right edge of the screen, bottom
				pn.y = vh - MARGIN - pn.h;
			} else if (pn.id.equals("effects")) {
				pn.x = vw - MARGIN - pn.w;
				pn.y = Math.max(MARGIN, vh / 2 - pn.h / 2);
			} else if (pn.id.startsWith("cnt_")) {
				int base = cfg.cntAlign == 1 ? Math.round((sw / 2 - 91) / s)                   // starts at the hotbar's left edge
						: cfg.cntAlign == 2 ? Math.round((sw / 2 + 91) / s) - cntTotal          // ends at the hotbar's right edge
						: (vw - cntTotal) / 2;                                                  // centred
				pn.x = base + cntDx.getOrDefault(pn.id, 0) + Math.round(cfg.cntOffsetX / s);
				pn.y = Math.round((sh - 54 - lift) / s) - pn.h // bottom edge sits above the health / armor bars
						- (cfg.on("compass") ? 16 : 0) // the compass takes that spot, the counters sit just above it
						+ Math.round(cfg.cntOffsetY / s);
			} else if (pn.id.equals("compass")) {
				pn.x = (vw - pn.w) / 2;
				pn.y = Math.round((sh - 54 - lift) / s) - pn.h; // centred above the hotbar, directly under the item counters
			} else {
				pn.x = right ? vw - MARGIN - pn.w : MARGIN;
				if (bottom) { pn.y = cursor - pn.h; cursor = pn.y - 4; }
				else { pn.y = cursor; cursor = pn.y + pn.h + 4; }
			}
		}
		return new Layout(list, s, vw, vh);
	}

	/** Panel background plus the accent style chosen in settings (side bar, top bar, border or none). */
	private void chrome(GuiGraphicsExtractor g, Panel pn, int accent) {
		g.fill(pn.x, pn.y, pn.x + pn.w, pn.y + pn.h, panelBg);
		switch (ClearCombatClient.CONFIG.accentStyle) {
			case 0 -> g.fill(pn.x, pn.y, pn.x + 2, pn.y + pn.h, accent);
			case 1 -> g.fill(pn.x, pn.y, pn.x + pn.w, pn.y + 2, accent);
			case 2 -> border(g, pn, accent);
			default -> { }
		}
	}

	/** A one-pixel frame around a panel (no background fill). */
	private void border(GuiGraphicsExtractor g, Panel pn, int accent) {
		g.fill(pn.x, pn.y, pn.x + pn.w, pn.y + 1, accent);
		g.fill(pn.x, pn.y + pn.h - 1, pn.x + pn.w, pn.y + pn.h, accent);
		g.fill(pn.x, pn.y, pn.x + 1, pn.y + pn.h, accent);
		g.fill(pn.x + pn.w - 1, pn.y, pn.x + pn.w, pn.y + pn.h, accent);
	}

	/**
	 * Text helper. When the panel background is (nearly) clear and "adaptive text" is on, text that is too close in
	 * brightness to the scene behind it flips to a dark or light shade instead of getting an outline.
	 */
	private void t(GuiGraphicsExtractor g, Font font, String text, int x, int y, int color, boolean shadow) {
		if (adaptive) color = contrastColor(color);
		if (ClearCombatClient.CONFIG.textOutline) {
			int oc = color & 0xFF000000;
			g.text(font, text, x - 1, y, oc, false);
			g.text(font, text, x + 1, y, oc, false);
			g.text(font, text, x, y - 1, oc, false);
			g.text(font, text, x, y + 1, oc, false);
		}
		g.text(font, text, x, y, color, shadow && !adaptive);
	}

	/** Rough brightness of what is behind the HUD: the block you look at, otherwise the sky / dimension. */
	private float lumTarget = 0.6f;
	private long lumAt;

	private void updateSceneLum(Minecraft mc) {
		// the expensive part (a long ray cast plus light lookups) is redone about 10 times a second; the smoothing below still runs every frame
		long now = System.currentTimeMillis();
		if (now - lumAt >= 100L) {
			lumAt = now;
			lumTarget = computeLumTarget(mc);
		}
		sceneLum += (lumTarget - sceneLum) * 0.06f;
	}

	private float computeLumTarget(Minecraft mc) {
		float target = 0.6f;
		if (mc.level != null && mc.player != null) {
			Level lvl = mc.level;
			if (lvl.dimension().equals(Level.NETHER)) target = 0.25f;
			else if (lvl.dimension().equals(Level.END)) target = 0.15f;
			else {
				float day = 1f - lvl.getSkyDarken() / 11f;
				target = 0.08f + 0.62f * day;
				if (lvl.getRainLevel(1f) > 0.2f) target *= 0.8f;
			}
			HitResult far = mc.player.pick(128.0, 1f, false);
			if (far instanceof BlockHitResult bhr && bhr.getType() == HitResult.Type.BLOCK) {
				var pos = bhr.getBlockPos();
				var mcol = lvl.getBlockState(pos).getMapColor(lvl, pos);
				if (mcol != null && mcol.col != 0) {
					float bl = ((mcol.col >> 16 & 255) * 0.299f + (mcol.col >> 8 & 255) * 0.587f + (mcol.col & 255) * 0.114f) / 255f;
					int light = lvl.getBrightness(LightLayer.BLOCK, pos.above());
					int sky = lvl.getBrightness(LightLayer.SKY, pos.above());
					float lit = Math.max(light, Math.max(0, sky - lvl.getSkyDarken())) / 15f;
					target = bl * (0.3f + 0.7f * lit);
				}
			}
		}
		return target;
	}

	/** Keeps text readable: when it is too close in brightness to the scene, flip it dark or light. */
	private int contrastColor(int argb) {
		float tl = CustomUi.luminance(argb);
		if (Math.abs(tl - sceneLum) >= 0.32f) return argb;
		int a = argb & 0xFF000000;
		if (sceneLum > 0.62f) return a | (CustomUi.mix(argb, 0xFF10161C, 0.8f) & 0xFFFFFF);
		return a | (CustomUi.mix(argb, 0xFFFFFFFF, 0.8f) & 0xFFFFFF);
	}

	/** Applies the idle-fade to a colour's alpha. */
	private int fa(int argb) {
		int a = Math.round((argb >>> 24) * fade * ClearCombatClient.CONFIG.hudOpacity);
		return (a << 24) | (argb & 0xFFFFFF);
	}

	private void drawCompass(GuiGraphicsExtractor g, LocalPlayer p, HudConfig cfg, Font font, Panel pn,
							 int accent, int labelCol, int valueCol, boolean shadow) {
		g.fill(pn.x, pn.y, pn.x + pn.w, pn.y + pn.h, panelBg);
		if (cfg.accentStyle == 2) border(g, pn, accent); // the background was already drawn above; drawing it twice would darken it
		float heading = Mth.wrapDegrees(p.getYRot() + 180f); // bearing from north, clockwise
		int cx = pn.x + pn.w / 2;
		float ppd = (pn.w / 2f - 8f) / 90f;
		for (int b = 0; b < 360; b += 15) {
			float off = Mth.wrapDegrees(b - heading);
			if (Math.abs(off) > 90f) continue;
			int px = cx + Math.round(off * ppd);
			if (b % 45 == 0) {
				String t = DIR8[b / 45];
				boolean main = b % 90 == 0;
				t(g, font, t, px - font.width(t) / 2, pn.y + 3, main ? valueCol : labelCol, shadow);
			} else {
				g.fill(px, pn.y + pn.h - 4, px + 1, pn.y + pn.h - 1, labelCol);
			}
		}
		g.fill(cx, pn.y, cx + 1, pn.y + 3, accent);
	}

	private static int count(LocalPlayer p, Item... kinds) {
		Inventory inv = p.getInventory();
		int total = 0;
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack st = inv.getItem(i);
			for (Item k : kinds) if (st.getItem() == k) { total += st.getCount(); break; }
		}
		return total;
	}

	private static String roman(int n) {
		String[] r = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
		return n >= 1 && n <= 10 ? r[n] : String.valueOf(n);
	}

	List<Row> buildRows(Minecraft mc, LocalPlayer p, HudConfig cfg) {
		List<Row> rows = new ArrayList<>();
		if (cfg.on("fps")) rows.add(new Row("FPS", String.valueOf(mc.getFps())));
		if (cfg.on("ping")) {
			var conn = mc.getConnection();
			PlayerInfo info = conn == null ? null : conn.getPlayerInfo(p.getUUID());
			if (info == null && conn != null) info = conn.getPlayerInfo(p.getName().getString());
			int ms = info == null ? 0 : info.getLatency();
				if (HudStats.pingMs >= 0 && System.currentTimeMillis() - HudStats.pingAt < 8000L) ms = Math.max(1, HudStats.pingMs); // our own measurement wins
			if (ms <= 0 && info != null && info.getTabListDisplayName() != null) {
				// Some servers put the ping in the tab-list name as text, e.g. "Name 45ms".
				var m = PING_TEXT
						.matcher(info.getTabListDisplayName().getString());
				if (m.find()) ms = Integer.parseInt(m.group(1));
			}
			String text;
			if (ms > 0) {
				text = ms + " ms";
			} else if (mc.hasSingleplayerServer()) {
				text = "local";
			} else {
				// Server hides tab-list latency: fall back to the server-list ping, if the game has one.
				var sd = mc.getCurrentServer();
				text = (sd != null && sd.ping > 0) ? "~" + sd.ping + " ms" : "n/a";
			}
			rows.add(new Row("Ping", text));
		}
		if (cfg.active("coords")) {
			rows.add(new Row("XYZ", String.format(Locale.ROOT, "%.0f  %.0f  %.0f", p.getX(), p.getY(), p.getZ())));
		}
		if (cfg.active("dimcoords")) {
			var dim = p.level().dimension();
			if (dim.equals(Level.OVERWORLD)) {
				rows.add(new Row("Nether", String.format(Locale.ROOT, "%.0f  %.0f", p.getX() / 8.0, p.getZ() / 8.0)));
			} else if (dim.equals(Level.NETHER)) {
				rows.add(new Row("Overworld", String.format(Locale.ROOT, "%.0f  %.0f", p.getX() * 8.0, p.getZ() * 8.0)));
			}
		}
		if (cfg.active("chunk")) {
			int bx = Mth.floor(p.getX()), bz = Mth.floor(p.getZ());
			rows.add(new Row("Chunk", (bx >> 4) + "  " + (bz >> 4) + "  (" + (bx & 15) + ", " + (bz & 15) + ")"));
		}
		if (cfg.on("facing")) {
			String d = p.getDirection().getName();
			rows.add(new Row("Facing", Character.toUpperCase(d.charAt(0)) + d.substring(1)));
		}
		if (cfg.active("biome") && mc.level != null) {
			String raw = mc.level.getBiome(p.blockPosition()).getRegisteredName();
			rows.add(new Row("Biome", prettyName(raw)));
		}
		if (cfg.on("look")) {
			rows.add(new Row("Look", String.format(Locale.ROOT, "%.0f / %.0f", Mth.wrapDegrees(p.getYRot()), p.getXRot())));
		}
		if (cfg.active("light") && mc.level != null) {
			var pos = p.blockPosition();
			int block = mc.level.getBrightness(LightLayer.BLOCK, pos);
			int sky = mc.level.getBrightness(LightLayer.SKY, pos);
			rows.add(new Row("Light", block + " block  " + sky + " sky"));
		}
		if (cfg.on("speed")) {
			var v = p.getDeltaMovement();
			rows.add(new Row("Speed", String.format(Locale.ROOT, "%.1f b/s", Math.hypot(v.x, v.z) * 20.0)));
		}
		if (cfg.on("memory")) {
			Runtime r = Runtime.getRuntime();
			long used = (r.totalMemory() - r.freeMemory()) >> 20;
			long max = r.maxMemory() >> 20;
			rows.add(new Row("Memory", used + " / " + max + " MB"));
		}
		if (cfg.on("session")) rows.add(new Row("Session", formatDuration(System.currentTimeMillis() - SESSION_START)));
		if (cfg.on("clock")) rows.add(new Row("Time", LocalTime.now().format(cfg.clock24 ? TIME_24 : TIME_12)));
		if (cfg.on("armor")) {
			EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
			StringBuilder sb = new StringBuilder();
			int minArmor = 100;
			for (EquipmentSlot slot : slots) {
				ItemStack st = p.getItemBySlot(slot);
				if (sb.length() > 0) sb.append("  ");
				if (st.isEmpty()) sb.append("-");
				else if (st.isDamageableItem()) {
					int pct = (st.getMaxDamage() - st.getDamageValue()) * 100 / st.getMaxDamage();
					minArmor = Math.min(minArmor, pct);
					sb.append(pct).append("%");
				} else sb.append("ok");
			}
			rows.add(new Row("Armor", sb.toString(), minArmor < 10 ? RED : 0));
		}
		ItemStack held = p.getMainHandItem();
		if (cfg.on("tool") && !held.isEmpty() && held.isDamageableItem()) {
			int left = held.getMaxDamage() - held.getDamageValue();
			rows.add(new Row("Tool", left + " / " + held.getMaxDamage(), left * 100 / held.getMaxDamage() < 10 ? RED : 0));
		}
		if (cfg.active("blockstate") && mc.level != null
				&& mc.hitResult instanceof BlockHitResult sh && sh.getType() == HitResult.Type.BLOCK) {
			BlockState bs = mc.level.getBlockState(sh.getBlockPos());
			rows.add(new Row("State of", bs.getBlock().getName().getString()));
			int shown = 0;
			for (Property<?> pr : bs.getProperties()) {
				if (shown >= 8) {
					rows.add(new Row("  ...", "+" + (bs.getProperties().size() - shown) + " more"));
					break;
				}
				rows.add(new Row("  " + pr.getName(), propValue(bs, pr)));
				shown++;
			}
			if (shown == 0) rows.add(new Row("  (none)", "no properties"));
		}
		if (cfg.active("crop") && mc.level != null
				&& mc.hitResult instanceof BlockHitResult ch && ch.getType() == HitResult.Type.BLOCK) {
			var st = mc.level.getBlockState(ch.getBlockPos());
			var blk = st.getBlock();
			boolean isCrop = st.is(BlockTags.CROPS) || blk instanceof NetherWartBlock
					|| blk instanceof CocoaBlock || blk instanceof SweetBerryBushBlock;
			if (isCrop) {
				for (Property<?> pr : st.getProperties()) {
					if (pr.getName().equals("age") && pr instanceof IntegerProperty ip) {
						int age = st.getValue(ip);
						int max = age;
						for (int v : ip.getPossibleValues()) max = Math.max(max, v);
						int pct = max > 0 ? age * 100 / max : 100;
						rows.add(new Row("Crop", blk.getName().getString()));
						rows.add(new Row("  growth", age + " / " + max + "  (" + pct + "%)" + (age >= max ? "  ripe" : "")));
						break;
					}
				}
			}
		}
		if (cfg.active("mob") && mc.crosshairPickEntity instanceof LivingEntity le && !(le instanceof Player)) {
			rows.add(new Row("Mob", le.getType().getDescription().getString()));
			rows.add(new Row("  health", String.format(Locale.ROOT, "%.1f / %.1f", le.getHealth(), le.getMaxHealth())));
			if (le.getArmorValue() > 0) rows.add(new Row("  armor", String.valueOf(le.getArmorValue())));
			rows.add(new Row("  distance", String.format(Locale.ROOT, "%.1f m", p.distanceTo(le))));
		}
		if (cfg.on("nearby") && mc.level != null) {
			int hostile = 0, other = 0;
			for (Entity e : mc.level.entitiesForRendering()) {
				if (e == p || !(e instanceof Mob) || p.distanceToSqr(e) > 32.0 * 32.0) continue;
				if (e instanceof Enemy) hostile++; else other++;
			}
			rows.add(new Row("Mobs", hostile + " hostile   " + other + " other"));
		}
		if (cfg.active("death")) {
			var dl = p.getLastDeathLocation();
			if (dl.isPresent()) {
				var gp = dl.get();
				var dp = gp.pos();
				String where = dp.getX() + "  " + dp.getY() + "  " + dp.getZ();
				if (gp.dimension().equals(p.level().dimension())) {
					double dd = Math.sqrt(p.distanceToSqr(dp.getX() + 0.5, dp.getY() + 0.5, dp.getZ() + 0.5));
					where += String.format(Locale.ROOT, "  (%.0f m)", dd);
				} else {
					where += "  (" + prettyName(gp.dimension().identifier().toString()) + ")";
				}
				rows.add(new Row("Died", where));
			}
		}
		if (cfg.on("cps")) rows.add(new Row("CPS  L / R", HudStats.cpsLeft() + " / " + HudStats.cpsRight()));
		if (cfg.on("reach")) {
			long since = System.currentTimeMillis() - HudStats.lastHitAt;
			if (HudStats.lastHitDist >= 0 && since < 10000L) {
				rows.add(new Row("Last hit", String.format(Locale.ROOT, "%.2f m   combo %d", HudStats.lastHitDist, since < 2000L ? HudStats.combo : 0)));
			} else {
				rows.add(new Row("Last hit", "-"));
			}
		}
		if (cfg.active("dbg_target") && mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK && mc.level != null) {
			var bp = hit.getBlockPos();
			String name = mc.level.getBlockState(bp).getBlock().getName().getString();
			rows.add(new Row("Target", name));
			rows.add(new Row("  at", bp.getX() + "  " + bp.getY() + "  " + bp.getZ()));
			rows.add(new Row("  face", hit.getDirection().getName()));
		}
		if (cfg.active("dbg_entity") && mc.crosshairPickEntity != null) {
			rows.add(new Row("Entity", mc.crosshairPickEntity.getDisplayName().getString()));
		}
		if (cfg.on("dbg_state")) {
			StringBuilder sb = new StringBuilder();
			sb.append(p.onGround() ? "ground" : "air");
			if (p.isSprinting()) sb.append(" sprint");
			if (p.isShiftKeyDown()) sb.append(" sneak");
			if (p.isSwimming()) sb.append(" swim");
			rows.add(new Row("State", sb.toString()));
			rows.add(new Row("Fall", String.format(Locale.ROOT, "%.1f", (double) p.fallDistance)));
		}
		if (cfg.on("dbg_velocity")) {
			var v = p.getDeltaMovement();
			rows.add(new Row("Vel", String.format(Locale.ROOT, "%.2f  %.2f  %.2f", v.x, v.y, v.z)));
		}
		if (cfg.on("dbg_ticks") && mc.level != null) {
			rows.add(new Row("Alive", p.tickCount + " ticks"));
			rows.add(new Row("World", mc.level.getGameTime() + " ticks"));
		}
		boolean anyBlocked = false;
		for (String id : HudConfig.RESTRICTED) if (cfg.on(id) && cfg.isBlocked(id)) anyBlocked = true;
		if (anyBlocked) rows.add(new Row("Blocked", "some info hidden by server"));
		return rows;
	}

	private static <T extends Comparable<T>> String propValue(BlockState st, Property<T> pr) {
		return pr.getName(st.getValue(pr));
	}

	/** "minecraft:dark_forest" -> "Dark Forest" */
	private static String prettyName(String id) {
		int colon = id.indexOf(':');
		String path = colon >= 0 ? id.substring(colon + 1) : id;
		StringBuilder sb = new StringBuilder();
		for (String part : path.split("[_/]")) {
			if (part.isEmpty()) continue;
			if (sb.length() > 0) sb.append(' ');
			sb.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
		}
		return sb.length() > 0 ? sb.toString() : id;
	}

	private static String formatDuration(long ms) {
		long s = ms / 1000, h = s / 3600, m = (s / 60) % 60, sec = s % 60;
		return h > 0 ? String.format(Locale.ROOT, "%d:%02d:%02d", h, m, sec) : String.format(Locale.ROOT, "%d:%02d", m, sec);
	}
}
