package com.clearcombat;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.debug.DebugScreenEntries;
import net.minecraft.client.gui.components.debug.DebugScreenEntryStatus;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.debug.DebugOptionsScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/** Fully custom-drawn settings UI (no vanilla buttons). Tabs, sliding switches, slider, colour swatches. */
public class SettingsScreen extends Screen {
	private static int PANEL = 0xF2121820;
	private static int ROW_BG = 0xFF1A212A;
	private static int ROW_HOVER = 0xFF232C38;
	private static int TEXT = 0xFFE6EDF3;
	private static int MUTED = 0xFF8B98A5;
	private static int OFF = 0xFF3A4450;

	/** Settings window colours come from the config (panel, row and text colour). */
	private static void applyTheme() {
		HudConfig c = ClearCombatClient.CONFIG;
		PANEL = 0xF2000000 | (c.uiPanelColor & 0xFFFFFF);
		ROW_BG = 0xFF000000 | (c.uiRowColor & 0xFFFFFF);
		ROW_HOVER = CustomUi.mix(ROW_BG, 0xFFFFFFFF, 0.06f);
		TEXT = 0xFF000000 | (c.uiTextColor & 0xFFFFFF);
		// never let the window become unreadable: if the text is too close to the row colour, use a safe one
		if (Math.abs(CustomUi.luminance(TEXT) - CustomUi.luminance(ROW_BG)) < 0.35f) {
			TEXT = CustomUi.luminance(ROW_BG) > 0.5f ? 0xFF10161C : 0xFFE6EDF3;
		}
		MUTED = CustomUi.mix(TEXT, ROW_BG, 0.45f);
		OFF = CustomUi.mix(ROW_BG, TEXT, 0.18f);
	}
	private static final String[] TABS = {"PvP", "Utility", "Debug", "Vanilla", "Settings"};
	private static final int ROW_H = 20, GAP = 2;

	private interface Element {
		int height();
		default String label() { return null; }
		void draw(GuiGraphicsExtractor g, int x, int y, int w, int mx, int my, int accent);
		default boolean click(int x, int y, int w, int mx, int my) { return false; }
		default void drag(int x, int w, int mx) {}
	}

	private final List<List<Element>> pages = new ArrayList<>();
	private final List<Identifier> vanillaIds = new ArrayList<>();
	private Font font;
	private int tab;
	private int px, py, pw, ph, top, bottom, total;
	private float scroll;
	private Element dragging;
	private CounterRow counterDrag;
	private int dragX, dragW;
	private int lastMx = -1, lastMy = -1;
	private String query = "";
	private boolean charEventsWork = false;
	private int pendingFallback = 0;
	private List<Element> results = new ArrayList<>();
	/** Work that changes the lists is queued here and run at the start of the next frame. */
	private Runnable pending;
	/** The key row currently waiting for a key press, if any. */
	private KeyRow capturing;

	public SettingsScreen() {
		super(Component.literal("Clear Combat"));
		buildPages();
	}

	// ---------------------------------------------------------------- pages

	private void buildPages() {
		HudConfig c = ClearCombatClient.CONFIG;

		List<Element> hud = new ArrayList<>();
		hud.add(new Section("UTILITY INFO"));
		for (String[] m : HudConfig.MODULES) {
			String id = m[0];
			if (java.util.Arrays.asList(PVP_IDS).contains(id)) continue;
			hud.add(new ToggleRow(m[1], () -> c.on(id), v -> c.set(id, v)).blocked(id));
		}

		List<Element> pvp = new ArrayList<>();
		pvp.add(new Section("QUICK SETUP"));
		pvp.add(new ActionRow("Turn on the PvP set (everything below)", () -> {
			for (String id : PVP_IDS) c.set(id, true);
			c.save();
		}));
		pvp.add(new ActionRow("Turn the PvP set off", () -> {
			for (String id : PVP_IDS) c.set(id, false);
			c.save();
		}));
		pvp.add(new Section("COMBAT INFO"));
		for (String id : PVP_IDS) {
			pvp.add(new ToggleRow(moduleLabel(id), () -> c.on(id), v -> c.set(id, v)).blocked(id));
		}
		pvp.add(new Section("HOTBAR AND ARMOR"));
		pvp.add(new ToggleRow("Armor + offhand on the left of the hotbar", () -> c.armorLeft, v -> c.armorLeft = v));
		pvp.add(new SliderRow("Hotbar opacity", "hotbar transparency opacity alpha see through", 0f, 1f,
				() -> c.hotbarAlpha, v -> c.hotbarAlpha = v));
		pvp.add(new ToggleRow("Selected slot: soft highlight instead of a box", () -> c.cleanSelection, v -> c.cleanSelection = v));
		pvp.add(new ToggleRow("Dark hotbar (needs dark mode in Settings; reloads resources)", () -> c.darkHotbar, v -> {
			c.darkHotbar = v;
			c.save();
			if (c.darkMode) { Minecraft mc = Minecraft.getInstance(); mc.execute(mc::reloadResourcePacks); }
		}));
		pvp.add(new ActionRow("Reset the hotbar to vanilla (opacity, selection box, dark frame)", () -> {
			boolean wasDark = c.darkMode && c.darkHotbar;
			c.hotbarAlpha = 1.0f;
			c.cleanSelection = false;
			c.darkHotbar = false;
			c.save();
			if (wasDark) { Minecraft mc = Minecraft.getInstance(); mc.execute(mc::reloadResourcePacks); }
		}));
		pvp.add(new Section("CONTROLS"));
		pvp.add(new ToggleRow("No scroll wheel (disables hotbar scrolling)", () -> c.noScroll, v -> c.noScroll = v));
		pvp.add(new ToggleRow("Toggle sprint (press once to keep sprinting)", () -> Minecraft.getInstance().options.toggleSprint().get(), v -> {
			Minecraft mc = Minecraft.getInstance();
			mc.options.toggleSprint().set(v);
			mc.options.save();
		}));
		pvp.add(new ToggleRow("Toggle sneak (press once to keep sneaking)", () -> Minecraft.getInstance().options.toggleCrouch().get(), v -> {
			Minecraft mc = Minecraft.getInstance();
			mc.options.toggleCrouch().set(v);
			mc.options.save();
		}));
		pvp.add(new KeyRow("Freelook (hold, looks around without turning)", "freelook free look camera hold key bind", ClearCombatClient::freelookMapping));
		pvp.add(new Section("VISUALS"));
		pvp.add(new ToggleRow("Fullbright", () -> c.fullbright, v -> c.fullbright = v));
		pvp.add(new KeyRow("Fullbright hotkey", "fullbright hotkey key bind bright", ClearCombatClient::fullbrightMapping));
		pvp.add(new ToggleRow("No fog", () -> c.noFog, v -> c.noFog = v));
		pvp.add(new Section(FogCompat.status() + (FogCompat.shaderPackActive() ? "  -  the shader pack may still draw its own fog" : "")));
		pvp.add(new Section("CUSTOM COUNTERS (drag a row to reorder, left to right)"));
		pvp.add(new ActionRow("Add the item in my main hand", () -> {
			var mc = Minecraft.getInstance();
			if (mc.player != null && !mc.player.getMainHandItem().isEmpty()) addCounter(mc.player.getMainHandItem().getItem());
		}));
		pvp.add(new ActionRow("Open the item picker (browse every item)", () ->
				pending = () -> Minecraft.getInstance().gui.setScreen(new ItemPickerScreen(this))));
		pvp.add(new Section("Or type an item name in the search box at the top and click it"));
		for (String cid : c.customCounters) pvp.add(new CounterRow(cid));
		pvp.add(new Section("ITEM COUNTERS"));
		pvp.add(new CycleRow("Counter alignment", "counter alignment align left centre center right hotbar", new String[]{"Center", "Left", "Right"}, () -> c.cntAlign, v -> c.cntAlign = v));
		pvp.add(islider("Counter spacing", "counter spacing gap distance between", 0, 16, () -> c.cntGap, v -> c.cntGap = v));
		pvp.add(islider("Counters: move left / right", "counter offset move horizontal x position", -200, 200, () -> c.cntOffsetX, v -> c.cntOffsetX = v));
		pvp.add(islider("Counters: move up / down", "counter offset move vertical y position", -100, 100, () -> c.cntOffsetY, v -> c.cntOffsetY = v));
		pvp.add(new CycleRow("Counter number style", "counter number format style x text", new String[]{"12x", "x12", "12"}, () -> c.cntFormat, v -> c.cntFormat = v));
		pvp.add(new ToggleRow("Hide a counter while you have none of that item", () -> c.cntHideZero, v -> c.cntHideZero = v));
		pvp.add(new ToggleRow("Counter turns amber when running low", () -> c.cntLow, v -> c.cntLow = v));
		pvp.add(islider("Counter is low at or below", "counter low warning amber threshold amount", 1, 64, () -> c.cntLowAt, v -> c.cntLowAt = v));
		pvp.add(new Section("ARMOR WARNING"));
		pvp.add(new ToggleRow("Armor durability warning (slot pulses red)", () -> c.armorWarn, v -> c.armorWarn = v));
		pvp.add(new SliderRow("Warn below (% durability)", "armor warning durability percent low", 1f, 50f,
				() -> c.armorWarnPct, v -> c.armorWarnPct = Math.max(1f, Math.min(50f, Math.round(v)))));
		pvp.add(new Section("PARTICLES AND ANIMATIONS"));
		pvp.add(new ToggleRow("Hide totem pop particles", () -> c.hideTotemParticles, v -> c.hideTotemParticles = v));
		pvp.add(new ToggleRow("Hide explosion and poof particles", () -> c.hideExplosionParticles, v -> c.hideExplosionParticles = v));
		pvp.add(new ToggleRow("Hide potion swirl particles", () -> c.hideEffectParticles, v -> c.hideEffectParticles = v));
		pvp.add(new SliderRow("Particle amount (all particles)", "particle amount reduce less fewer percent", 0f, 1f,
				() -> c.particleAmount, v -> c.particleAmount = Math.max(0f, Math.min(1f, v))));
		pvp.add(new ToggleRow("No hurt tilt (screen does not tilt when hit)", () -> c.noHurtTilt, v -> c.noHurtTilt = v));
		pvp.add(new Section("FIRE AND SHIELD"));
		pvp.add(new ToggleRow("Low fire", () -> c.lowFire, v -> c.lowFire = v));
		pvp.add(new SliderRow("Fire height", "Fire height lower low fire overlay amount", 0f, 0.6f,
				() -> c.lowFireAmount, v -> c.lowFireAmount = v));
		pvp.add(new ToggleRow("Low shield", () -> c.lowShield, v -> c.lowShield = v));
		pvp.add(new SliderRow("Shield height", "Shield height lower low shield amount", 0f, 0.6f,
				() -> c.lowShieldAmount, v -> c.lowShieldAmount = v));
		pvp.add(new ToggleRow("Small totem (held in hand)", () -> c.smallTotem, v -> c.smallTotem = v));
		pvp.add(new ToggleRow("Small totem pop (animation)", () -> c.smallPop, v -> c.smallPop = v));
		pvp.add(new SliderRow("Totem pop size", "Totem pop size small animation scale", 0.2f, 1f,
				() -> c.popScale, v -> c.popScale = Math.max(0.2f, Math.min(1f, v))));
		pvp.add(new SliderRow("Totem size", "Totem size small held totem scale", 0.2f, 1f,
				() -> c.totemScale, v -> c.totemScale = Math.max(0.2f, Math.min(1f, v))));
		hud.add(new Section("SHULKER PREVIEW"));
		hud.add(new ToggleRow("Shulker box contents preview (tooltip)", () -> c.shulkerPreview, v -> c.shulkerPreview = v));
		hud.add(new ToggleRow("Shulker preview only while holding Shift", () -> c.shulkerNeedsShift, v -> c.shulkerNeedsShift = v));
		hud.add(new ToggleRow("Hold Ctrl over an item to freeze (lock) its tooltip", () -> c.lockTooltip, v -> c.lockTooltip = v));
		hud.add(new Section("ZOOM"));
		hud.add(new KeyRow("Zoom key (hold)", "zoom key hold bind", ClearCombatClient::zoomMapping));
		hud.add(new SliderRow("Zoom strength", "Zoom strength level magnify amount", 1.5f, 50f,
				() -> c.zoomLevel, v -> c.zoomLevel = v));
		hud.add(new ToggleRow("Smooth zoom", () -> c.smoothZoom, v -> c.smoothZoom = v));
		hud.add(new ToggleRow("Scroll wheel changes zoom while zooming", () -> c.scrollZoom, v -> c.scrollZoom = v));
		hud.add(new Section("INVENTORY MOUSE HELPERS"));
		hud.add(new ToggleRow("Right-drag spreads one item per slot", () -> c.mtRmb, v -> c.mtRmb = v));
		hud.add(new ToggleRow("Left-drag picks up matching items (with an item)", () -> c.mtLmbItem, v -> c.mtLmbItem = v));
		hud.add(new ToggleRow("Shift + left-drag quick-moves items", () -> c.mtLmbNoItem, v -> c.mtLmbNoItem = v));
		hud.add(new ToggleRow("Scroll wheel moves items between inventories", () -> c.mtWheel, v -> c.mtWheel = v));
		hud.add(new ToggleRow("Scroll: search last slot to first", () -> c.mtLastToFirst, v -> c.mtLastToFirst = v));
		hud.add(new ToggleRow("Scroll: invert direction", () -> c.mtInvertScroll, v -> c.mtInvertScroll = v));
		hud.add(new ToggleRow("Scroll: direction follows where the other inventory is", () -> c.mtPositionAware, v -> c.mtPositionAware = v));
		hud.add(new ToggleRow("Scroll: amount follows wheel speed (off = one item)", () -> c.mtScrollProportional, v -> c.mtScrollProportional = v));
		hud.add(new Section("CREATIVE FLIGHT"));
		hud.add(new ToggleRow("Ctrl + scroll wheel changes flight speed", () -> c.flightScroll, v -> c.flightScroll = v));
		hud.add(new SliderRow("Flight speed", "Flight speed creative fly multiplier", 0.25f, 50f,
				() -> c.flightMult, v -> c.flightMult = v));
		hud.add(new Section("GAMEMODE (needs cheats / operator)"));
		hud.add(new KeyRow("Creative / survival hotkey", "hotkey key bind gamemode creative survival", ClearCombatClient::gamemodeMapping));
		hud.add(new ActionRow("Switch creative / survival", () -> ClearCombatClient.toggleGamemode(Minecraft.getInstance())));
		pages.add(pvp);
		pages.add(hud);

		List<Element> dbg = new ArrayList<>();
		dbg.add(new Section("DEBUG LINES ON THE HUD"));
		for (String[] m : HudConfig.DEBUG) {
			String id = m[0];
			dbg.add(new ToggleRow(m[1], () -> c.on(id), v -> c.set(id, v)).blocked(id));
		}
		pages.add(dbg);

		List<Element> van = new ArrayList<>();
		van.add(new Section("VANILLA OVERLAYS"));
		addVanilla(van, DebugScreenEntries.ENTITY_HITBOXES, "Entity hitboxes");
		addVanilla(van, DebugScreenEntries.CHUNK_BORDERS, "Chunk borders");
		addVanilla(van, DebugScreenEntries.THREE_DIMENSIONAL_CROSSHAIR, "3D crosshair");
		addVanilla(van, DebugScreenEntries.VISUALIZE_COLLISION_BOXES, "Collision boxes");
		addVanilla(van, DebugScreenEntries.VISUALIZE_SOLID_FACES, "Solid faces");
		addVanilla(van, DebugScreenEntries.VISUALIZE_BLOCK_LIGHT_LEVELS, "Block light levels");
		addVanilla(van, DebugScreenEntries.VISUALIZE_SKY_LIGHT_LEVELS, "Sky light levels");
		addVanilla(van, DebugScreenEntries.VISUALIZE_HEIGHTMAP, "Heightmap");
		addVanilla(van, DebugScreenEntries.VISUALIZE_WATER_LEVELS, "Water levels");
		addVanilla(van, DebugScreenEntries.VISUALIZE_ENTITY_SUPPORTING_BLOCKS, "Supporting blocks");
		addVanilla(van, DebugScreenEntries.CHUNK_SECTION_PATHS, "Chunk section paths");
		addVanilla(van, DebugScreenEntries.BIOME, "Biome line");
		van.add(new Section("MORE"));
		van.add(new ActionRow("Open vanilla debug options (F3+F6)", () -> {
			ClearCombatClient.CONFIG.save();
			Minecraft.getInstance().debugEntries.save();
			Minecraft.getInstance().gui.setScreen(new DebugOptionsScreen());
		}));
		pages.add(van);

		List<Element> disp = new ArrayList<>();
		disp.add(new Section("GENERAL"));
		disp.add(new ToggleRow("Clear Combat on (off = every feature disabled, settings kept)", () -> c.modEnabled, v -> c.modEnabled = v));
		disp.add(new ToggleRow("HUD enabled", () -> c.enabled, v -> c.enabled = v));
		disp.add(new ToggleRow("24-hour clock (military time)", () -> c.clock24, v -> c.clock24 = v));
		disp.add(new ToggleRow("Text shadow", () -> c.textShadow, v -> c.textShadow = v));
		disp.add(new ToggleRow("Adaptive text color when HUD is clear (experimental)", () -> c.adaptiveText, v -> c.adaptiveText = v));
		disp.add(new ToggleRow("Box behind item counters and armor", () -> c.itemBoxes, v -> c.itemBoxes = v));
		disp.add(new ToggleRow("Fade HUD when idle", () -> c.fadeIdle, v -> c.fadeIdle = v));
		disp.add(new ToggleRow("Hide HUD in menus", () -> c.hideInMenus, v -> c.hideInMenus = v));
		disp.add(new ToggleRow("Hide HUD when spectating / cutscenes", () -> c.hideSpectate, v -> c.hideSpectate = v));
		disp.add(new Section("MENUS"));
		disp.add(new ToggleRow("Dark mode (inventory, chests, buttons; reloads resources)", () -> c.darkMode, v -> {
			c.darkMode = v;
			c.save();
			Minecraft mc = Minecraft.getInstance();
			mc.execute(mc::reloadResourcePacks);
		}));
		disp.add(new Section("LAYOUT"));
		disp.add(new PositionRow("Position", () -> ClearCombatClient.CONFIG.corner, v -> ClearCombatClient.CONFIG.corner = v));
		disp.add(new ScaleRow());
		disp.add(new ActionRow("Move panels (drag them around)", () -> {
			ClearCombatClient.CONFIG.save();
			Minecraft.getInstance().gui.setScreen(new MoveScreen());
		}));
		disp.add(new ActionRow("Reset panel positions", () -> {
			ClearCombatClient.CONFIG.positions.clear();
			ClearCombatClient.CONFIG.save();
		}));
		disp.add(new Section("APPEARANCE"));
		disp.add(new SliderRow("UI clearness", "UI clearness transparency opacity see through", 0f, 0.7f,
				() -> c.uiClearness, v -> c.uiClearness = v));
		disp.add(new SliderRow("Overlay dim", "Overlay dim backdrop background darkness", 0f, 0.85f,
				() -> c.overlayDim, v -> c.overlayDim = v));
		disp.add(new SliderRow("HUD clearness", "HUD clearness transparency opacity panel", 0f, 1.0f,
				() -> c.hudClearness, v -> c.hudClearness = v));
		disp.add(new Section("COLORS"));
		disp.add(new AccentRow("Accent", "Accent colour color", () -> c.accent, v -> c.accent = v));
		disp.add(new AccentRow("Label color", "Label colour color text", () -> c.labelColor, v -> c.labelColor = v));
		disp.add(new AccentRow("Value color", "Value colour color text", () -> c.valueColor, v -> c.valueColor = v));
		disp.add(new Section("HUD LOOK"));
		disp.add(new CycleRow("Accent style", "accent style bar border panel look", new String[]{"Side bar", "Top bar", "Border", "None"}, () -> c.accentStyle, v -> c.accentStyle = v));
		disp.add(new AccentRow("Panel background color", "panel background colour color", () -> c.panelColor, v -> c.panelColor = v));
		disp.add(new SliderRow("HUD opacity (everything)", "hud opacity alpha transparency overall", 0.2f, 1f, () -> c.hudOpacity, v -> c.hudOpacity = v));
		disp.add(islider("Row spacing", "row spacing line height panel", 9, 18, () -> c.rowSpacing, v -> c.rowSpacing = v));
		disp.add(islider("Panel padding", "panel padding inner margin", 2, 10, () -> c.panelPad, v -> c.panelPad = v));
		disp.add(new ToggleRow("Text outline", () -> c.textOutline, v -> c.textOutline = v));
		disp.add(islider("Compass width", "compass bar width size", 100, 300, () -> c.compassWidth, v -> c.compassWidth = v));
		disp.add(new AccentRow("Good color (healthy values)", "good colour color green", () -> c.colorGood, v -> c.colorGood = v));
		disp.add(new AccentRow("Warning color", "warning colour color amber", () -> c.colorWarn, v -> c.colorWarn = v));
		disp.add(new AccentRow("Bad color (low / empty)", "bad colour color red", () -> c.colorBad, v -> c.colorBad = v));
		disp.add(new Section("SETTINGS WINDOW"));
		disp.add(new AccentRow("Window background color", "window background panel colour color ui", () -> c.uiPanelColor, v -> c.uiPanelColor = v));
		disp.add(new AccentRow("Row color", "row colour color ui", () -> c.uiRowColor, v -> c.uiRowColor = v));
		disp.add(new AccentRow("Text color", "text colour color ui", () -> c.uiTextColor, v -> c.uiTextColor = v));
		disp.add(new ActionRow("Reset the window colors to default", () -> {
			c.uiPanelColor = 0x121820;
			c.uiRowColor = 0x1A212A;
			c.uiTextColor = 0xE6EDF3;
			c.save();
		}));
		disp.add(new SliderRow("Corner roundness", "corner roundness round radius square ui", 0f, 2f, () -> c.uiRound, v -> c.uiRound = v));
		disp.add(islider("Window width (reopen to apply)", "window width size ui", 300, 600, () -> c.uiWidth, v -> c.uiWidth = v));
		disp.add(islider("Window height (reopen to apply)", "window height size ui", 240, 500, () -> c.uiHeight, v -> c.uiHeight = v));
		disp.add(new Section("PROFILES"));
		for (int i = 0; i < HudConfig.PROFILE_NAMES.length; i++) disp.add(new ProfileRow(i));
		disp.add(new Section("RESET"));
		disp.add(new ResetRow());
		pages.add(disp);
	}

	/** Adds an item to the custom counters (rebuilt on the next frame, so the lists are not changed mid-click). */
	private void addCounter(net.minecraft.world.item.Item item) {
		HudConfig c = ClearCombatClient.CONFIG;
		String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).toString();
		if (c.customCounters.contains(id) || c.customCounters.size() >= HudConfig.MAX_CUSTOM) return;
		c.customCounters.add(id);
		c.save();
		pending = this::rebuildAll;
	}

	private void removeCounter(String id) {
		HudConfig c = ClearCombatClient.CONFIG;
		c.customCounters.remove(id);
		c.save();
		pending = this::rebuildAll;
	}

	/** Called when the item picker closes, so the list of added counters is up to date. */
	void refreshCounters() { rebuildAll(); }

	private void rebuildAll() {
		pages.clear();
		vanillaIds.clear();
		buildPages();
		rebuildResults();
		clampScroll();
	}

	private static final String[] PVP_IDS = {
			"fps", "ping", "cps", "reach", "satoverlay", "armoricons", "potiontypes", "armor", "tool",
			"movetag", "effects"};

	private static String moduleLabel(String id) {
		for (String[] m : HudConfig.MODULES) if (m[0].equals(id)) return m[1];
		for (String[] m : HudConfig.DEBUG) if (m[0].equals(id)) return m[1];
		return id;
	}

	private void addVanilla(List<Element> list, Identifier id, String label) {
		vanillaIds.add(id);
		list.add(new ToggleRow(label,
				() -> Minecraft.getInstance().debugEntries.getStatus(id) == DebugScreenEntryStatus.ALWAYS_ON,
				v -> Minecraft.getInstance().debugEntries.setStatus(id,
						v ? DebugScreenEntryStatus.ALWAYS_ON : DebugScreenEntryStatus.NEVER)));
	}

	// ---------------------------------------------------------------- search

	private List<Element> currentList() {
		return query.isEmpty() ? pages.get(tab) : results;
	}

	private record Hit(int score, Element element) {}

	private void rebuildResults() {
		results = new ArrayList<>();
		if (query.isBlank()) return;
		List<Hit> hits = new ArrayList<>();
		java.util.Set<String> seen = new java.util.HashSet<>();
		for (List<Element> page : pages) {
			for (Element el : page) {
				String label = el.label();
				if (label == null) continue;
				if (!seen.add(label)) continue; // the HUD and PvP tabs share some toggles; show each once
				int sc = fuzzy(query, label);
				if (sc >= 0) hits.add(new Hit(sc, el));
			}
		}
		hits.sort(Comparator.comparingInt((Hit h) -> h.score()).reversed());
		results.add(new Section(hits.isEmpty() ? "NO MATCHES" : hits.size() + (hits.size() == 1 ? " RESULT" : " RESULTS")));
		for (Hit h : hits) results.add(h.element());
		if (query.trim().length() >= 2) {
			String q = query.trim().toLowerCase(java.util.Locale.ROOT);
			String qid = q.replace(' ', '_');
			List<Element> items = new ArrayList<>();
			for (var item : net.minecraft.core.registries.BuiltInRegistries.ITEM) {
				if (item == net.minecraft.world.item.Items.AIR) continue;
				String key = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).toString();
				if (ClearCombatClient.CONFIG.customCounters.contains(key)) continue;
				String name = new net.minecraft.world.item.ItemStack(item).getHoverName().getString().toLowerCase(java.util.Locale.ROOT);
				if (name.contains(q) || key.contains(qid)) {
					items.add(new ItemAddRow(item));
					if (items.size() >= 8) break;
				}
			}
			if (!items.isEmpty()) {
				results.add(new Section("ADD AN ITEM COUNTER"));
				results.addAll(items);
			}
		}
	}

	/** Higher is better; -1 = no match. Handles substrings, in-order letters ("fpsh" -> "FPS") and small typos ("coordnates"). */
	private static int fuzzy(String query, String label) {
		String q = query.toLowerCase().trim();
		String l = label.toLowerCase();
		if (q.isEmpty()) return 0;

		int at = l.indexOf(q);
		if (at >= 0) return 1000 - at * 5 - (l.length() - q.length());

		// letters in order (spaces ignored)
		String qc = q.replace(" ", "");
		int qi = 0, score = 0, last = -2;
		for (int i = 0; i < l.length() && qi < qc.length(); i++) {
			if (l.charAt(i) == qc.charAt(qi)) {
				score += 10;
				if (last == i - 1) score += 15;
				if (i == 0 || l.charAt(i - 1) == ' ') score += 10;
				last = i;
				qi++;
			}
		}
		if (qi == qc.length() && qc.length() >= 2) return 300 + score - l.length();

		// typo tolerance, per word
		String[] words = l.split("[^a-z0-9]+");
		int total = 0;
		for (String t : q.split("\\s+")) {
			int best = Integer.MAX_VALUE;
			for (String w : words) {
				if (w.isEmpty()) continue;
				best = Math.min(best, lev(t, w));
				best = Math.min(best, lev(t, w.substring(0, Math.min(w.length(), t.length()))));
			}
			int allowed = t.length() <= 3 ? 0 : (t.length() <= 6 ? 1 : 2);
			if (best > allowed) return -1;
			total += best;
		}
		return 200 - total * 40 - l.length();
	}

	private static int lev(String a, String b) {
		int[] prev = new int[b.length() + 1], cur = new int[b.length() + 1];
		for (int j = 0; j <= b.length(); j++) prev[j] = j;
		for (int i = 1; i <= a.length(); i++) {
			cur[0] = i;
			for (int j = 1; j <= b.length(); j++) {
				int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
				cur[j] = Math.min(Math.min(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost);
			}
			int[] t = prev; prev = cur; cur = t;
		}
		return prev[b.length()];
	}

	// ---------------------------------------------------------------- layout

	@Override
	protected void init() {
		font = Minecraft.getInstance().font;
		pw = Math.min(ClearCombatClient.CONFIG.uiWidth, this.width - 20);
		ph = Math.min(ClearCombatClient.CONFIG.uiHeight, this.height - 20);
		px = (this.width - pw) / 2;
		py = (this.height - ph) / 2;
		top = py + 78;
		bottom = py + ph - 18;
	}

	private int rowX() { return px + 10; }
	private int rowW() { return pw - 20 - 8; }

	private int[] layout(List<Element> list) {
		int[] ys = new int[list.size()];
		int y = top - (int) scroll;
		for (int i = 0; i < ys.length; i++) {
			ys[i] = y;
			y += list.get(i).height() + GAP;
		}
		total = y + (int) scroll - top;
		return ys;
	}

	private void clampScroll() {
		float max = Math.max(0, total - (bottom - top));
		if (scroll < 0) scroll = 0;
		if (scroll > max) scroll = max;
	}

	// ---------------------------------------------------------------- drawing helpers

	/**
	 * Rounded rectangle with smooth, anti-aliased corners. Drawn at real screen-pixel resolution
	 * (GUI pixels are big squares at higher GUI scales), with partially transparent edge pixels.
	 */
	static void rr(GuiGraphicsExtractor g, int x, int y, int w, int h, int r, int color) {
		int alpha = color >>> 24;
		if (w <= 0 || h <= 0 || alpha == 0) return;
		int sc = Math.max(1, (int) Math.round(Minecraft.getInstance().getWindow().getGuiScale()));
		int X = x * sc, Y = y * sc, W = w * sc, H = h * sc;
		int R = Math.min(Math.round(r * sc * ClearCombatClient.CONFIG.uiRound), Math.min(W, H) / 2);
		int rgb = color & 0xFFFFFF;

		g.pose().pushMatrix();
		g.pose().scale(1f / sc, 1f / sc);
		g.fill(X, Y + R, X + W, Y + H - R, color);
		for (int j = 0; j < R; j++) {
			double ry = R - (j + 0.5);
			double xl = R - Math.sqrt(Math.max(0.0, (double) R * R - ry * ry)); // exact left edge on this row
			int edge = (int) Math.floor(xl);
			int full = (int) Math.ceil(xl);
			double cov = 1.0 - (xl - edge);                                     // coverage of the edge pixel
			int edgeColor = (Math.round((float) (alpha * cov)) << 24) | rgb;
			for (int side = 0; side < 2; side++) {
				int yy = side == 0 ? Y + j : Y + H - 1 - j;
				if (full < W - full) g.fill(X + full, yy, X + W - full, yy + 1, color);
				if (edge < full && cov > 0.02) {
					g.fill(X + edge, yy, X + edge + 1, yy + 1, edgeColor);
					g.fill(X + W - edge - 1, yy, X + W - edge, yy + 1, edgeColor);
				}
			}
		}
		g.pose().popMatrix();
	}

	/** Applies the user's UI clearness (transparency) to a colour. */
	static int ui(int color) {
		int a = Math.round((color >>> 24) * (1f - ClearCombatClient.CONFIG.uiClearness));
		return (a << 24) | (color & 0xFFFFFF);
	}

	private static int lerp(int a, int b, float t) {
		int ar = a >> 16 & 255, ag = a >> 8 & 255, ab = a & 255;
		int br = b >> 16 & 255, bg = b >> 8 & 255, bb = b & 255;
		return 0xFF000000 | ((int) (ar + (br - ar) * t) << 16) | ((int) (ag + (bg - ag) * t) << 8) | (int) (ab + (bb - ab) * t);
	}

	private boolean inView(int mx, int my) { return my >= top && my < bottom; }

	// ---------------------------------------------------------------- screen overrides

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
		int a = Math.round(255f * ClearCombatClient.CONFIG.overlayDim);
		if (a > 0) g.fill(0, 0, this.width, this.height, a << 24);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
		lastMx = mx;
		lastMy = my;
		if (pending != null) { Runnable r = pending; pending = null; r.run(); }
		applyTheme();
		int accent = 0xFF000000 | ClearCombatClient.CONFIG.accent;

		rr(g, px - 1, py - 1, pw + 2, ph + 2, 5, ui(0x66000000));
		rr(g, px, py, pw, ph, 5, ui(PANEL));

		// header
		g.fill(px + 10, py + 10, px + 13, py + 23, accent);
		g.text(font, "Clear Combat", px + 19, py + 12, TEXT, false);
		boolean closeHover = mx >= px + pw - 26 && mx < px + pw - 8 && my >= py + 8 && my < py + 24;
		rr(g, px + pw - 26, py + 8, 18, 16, 3, closeHover ? 0xFFB4443F : ui(0xFF222B35));
		g.text(font, "x", px + pw - 26 + (18 - font.width("x")) / 2, py + 12, TEXT, false);

		// tabs
		int tw = (pw - 20) / TABS.length;
		for (int i = 0; i < TABS.length; i++) {
			int tx = px + 10 + i * tw;
			boolean sel = i == tab;
			boolean hov = mx >= tx && mx < tx + tw - 2 && my >= py + 30 && my < py + 50;
			rr(g, tx, py + 30, tw - 2, 20, 3, sel ? ui(0xFF1F2933) : (hov ? ui(0xFF181F27) : 0x00000000));
			g.text(font, TABS[i], tx + (tw - 2 - font.width(TABS[i])) / 2, py + 36, sel ? TEXT : MUTED, false);
			if (sel) g.fill(tx + 8, py + 48, tx + tw - 10, py + 50, accent);
		}
		g.fill(px + 10, py + 52, px + pw - 10, py + 53, 0xFF222B35);

		// search bar
		rr(g, px + 10, py + 57, pw - 20, 16, 3, ui(0xFF1A212A));
		g.fill(px + 12, py + 72, px + pw - 12, py + 73, query.isEmpty() ? OFF : accent);
		if (query.isEmpty()) {
			g.text(font, "Search settings...", px + 16, py + 61, 0xFF55606C, false);
		} else {
			g.text(font, query, px + 16, py + 61, TEXT, false);
		}
		if ((System.currentTimeMillis() / 500) % 2 == 0) {
			g.fill(px + 16 + font.width(query), py + 60, px + 17 + font.width(query), py + 70, accent);
		}

		// content
		List<Element> list = currentList();
		int[] ys = layout(list);
		clampScroll();
		ys = layout(list);

		g.enableScissor(px + 6, top, px + pw - 6, bottom);
		for (int i = 0; i < ys.length; i++) {
			Element e = list.get(i);
			if (ys[i] + e.height() < top || ys[i] > bottom) continue;
			e.draw(g, rowX(), ys[i], rowW(), mx, my, accent);
		}
		g.disableScissor();

		// scrollbar
		int view = bottom - top;
		if (total > view) {
			int barH = Math.max(16, view * view / total);
			int barY = top + (int) ((view - barH) * (scroll / (total - view)));
			rr(g, px + pw - 9, barY, 3, barH, 1, ui(0xFF3A4450));
		}

		g.text(font, "Esc to close", px + 10, py + ph - 12, 0xFF55606C, false);
		if (HudConfig.serverRestricts()) {
			String note = "Some features are blocked by this server's settings";
			g.text(font, note, px + pw - 10 - font.width(note), py + ph - 12, 0xFFF0B429, false);
		}
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
		int mx = (int) e.x(), my = (int) e.y();
		// The render pass gives us the cursor in GUI coordinates; prefer it if the event disagrees.
		if (lastMx >= 0 && (Math.abs(mx - lastMx) > 3 || Math.abs(my - lastMy) > 3)) { mx = lastMx; my = lastMy; }
		if (e.button() != 0 && e.button() != 1) return super.mouseClicked(e, doubleClick); // left click is 1 in 26.3 (0 kept for safety)

		if (mx >= px + pw - 26 && mx < px + pw - 8 && my >= py + 8 && my < py + 24) { this.onClose(); return true; }

		int tw = (pw - 20) / TABS.length;
		for (int i = 0; i < TABS.length; i++) {
			int tx = px + 10 + i * tw;
			if (mx >= tx && mx < tx + tw - 2 && my >= py + 30 && my < py + 50) {
				tab = i;
				query = "";
				scroll = 0;
				return true;
			}
		}

		if (inView(mx, my)) {
			List<Element> list = currentList();
			int[] ys = layout(list);
			for (int i = 0; i < ys.length; i++) {
				Element el = list.get(i);
				if (my >= ys[i] && my < ys[i] + el.height() && mx >= rowX() && mx < rowX() + rowW()) {
					if (el.click(rowX(), ys[i], rowW(), mx, my)) {
						dragging = el;
						dragX = rowX();
						dragW = rowW();
						return true;
					}
				}
			}
		}
		return super.mouseClicked(e, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
		if (counterDrag != null) {
			int my = (int) e.y();
			if (lastMy >= 0 && Math.abs(my - lastMy) > 3) my = lastMy;
			List<Element> list = currentList();
			int f = -1, n = 0;
			for (int i = 0; i < list.size(); i++) if (list.get(i) instanceof CounterRow) { if (f < 0) f = i; n++; }
			int cur = list.indexOf(counterDrag) - f;
			if (f >= 0 && cur >= 0 && n > 1) {
				int[] ys = layout(list);
				int step = Math.max(1, ys[f + 1] - ys[f]);
				int k = Math.max(0, Math.min(n - 1, (my - ys[f]) / step));
				if (my < ys[f]) k = 0;
				if (k != cur) {
					list.remove(f + cur);
					list.add(f + k, counterDrag);
					HudConfig c = ClearCombatClient.CONFIG;
					String id = c.customCounters.remove(cur);
					c.customCounters.add(k, id);
				}
			}
			return true;
		}
		if (dragging != null) {
			dragging.drag(dragX, dragW, (int) e.x());
			return true;
		}
		return super.mouseDragged(e, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent e) {
		if (counterDrag != null) {
			counterDrag = null;
			dragging = null;
			ClearCombatClient.CONFIG.save();
			pending = this::rebuildAll;
			return true;
		}
		if (dragging != null) {
			dragging = null;
			return true;
		}
		return super.mouseReleased(e);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		scroll -= (float) scrollY * 18f;
		clampScroll();
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		if (capturing != null) {
			KeyRow row = capturing;
			capturing = null;
			int code = e.keycode();
			if (code == 27) return true; // Esc cancels
			KeyMapping m = row.mapping.get();
			m.setKey(code == 8 ? InputConstants.UNKNOWN : InputConstants.getKey(e)); // Backspace unbinds
			KeyMapping.resetMapping();
			Minecraft.getInstance().options.save();
			return true;
		}
		int k = e.keycode(); // 26.3: letters = lowercase ASCII, Backspace = 8, Esc = 27, '\\' = 92
		// Backup typing path, used only until a real character event has been seen.
		if (!charEventsWork) {
			int ch = 0;
			if (k >= 97 && k <= 122) ch = k;       // a-z
			else if (k >= 48 && k <= 57) ch = k;   // 0-9
			else if (k == 32) ch = 32;             // space
			if (ch != 0 && query.length() < 32) {
				query += (char) ch;
				pendingFallback = ch;
				scroll = 0;
				rebuildResults();
				return true;
			}
		}
		if (k == 8) { // backspace
			if (!query.isEmpty()) {
				query = query.substring(0, query.length() - 1);
				scroll = 0;
				rebuildResults();
			}
			return true;
		}
		if (k == 27 && !query.isEmpty()) { // Esc clears the search first
			query = "";
			scroll = 0;
			return true;
		}
		if (k == 92 && query.isEmpty()) { // backslash closes too
			this.onClose();
			return true;
		}
		return super.keyPressed(e);
	}

	@Override
	public boolean charTyped(CharacterEvent e) {
		int cp = e.codepoint();
		charEventsWork = true;
		if (pendingFallback != 0) { // this key was already typed by the backup path
			int pf = pendingFallback;
			pendingFallback = 0;
			if (Character.toLowerCase(cp) == pf) return true;
		}
		if (cp < 32 || cp == 127 || cp == 92 || query.length() >= 32) return true;
		query += new String(Character.toChars(cp));
		scroll = 0;
		rebuildResults();
		return true;
	}

	/** Runs on every way of leaving the screen (Esc, the close button, opening another screen), so nothing is lost. */
	@Override
	public void removed() {
		ClearCombatClient.CONFIG.save();
		super.removed();
	}

	@Override
	public void onClose() {
		ClearCombatClient.CONFIG.save();
		Minecraft.getInstance().debugEntries.save();
		super.onClose();
	}

	// ---------------------------------------------------------------- elements

	private final class Section implements Element {
		private final String title;
		Section(String title) { this.title = title; }
		public int height() { return 14; }
		public void draw(GuiGraphicsExtractor g, int x, int y, int w, int mx, int my, int accent) {
			g.text(font, title, x + 2, y + 4, MUTED, false);
		}
	}

	/** A slider for a whole number. */
	private SliderRow islider(String title, String keywords, int lo, int hi, IntSupplier get, IntConsumer set) {
		return new SliderRow(title, keywords, (float) lo, (float) hi, () -> (float) get.getAsInt(),
				v -> set.accept(Math.max(lo, Math.min(hi, Math.round(v))))).whole();
	}

	/** A row of pills; click one to pick it. */
	private final class CycleRow implements Element {
		private final String title, keywords;
		private final String[] names;
		private final IntSupplier get;
		private final IntConsumer set;
		CycleRow(String title, String keywords, String[] names, IntSupplier get, IntConsumer set) {
			this.title = title; this.keywords = keywords; this.names = names; this.get = get; this.set = set;
		}
		public int height() { return ROW_H; }
		public String label() { return title + " " + keywords; }
		private int total() {
			int t = 0;
			for (String n : names) t += font.width(n) + 12 + 3;
			return t - 3;
		}
		public void draw(GuiGraphicsExtractor g, int x, int y, int w, int mx, int my, int accent) {
			rr(g, x, y, w, ROW_H, 3, ui(ROW_BG));
			g.text(font, title, x + 8, y + 6, TEXT, false);
			int sx = x + w - 8 - total();
			for (int i = 0; i < names.length; i++) {
				int pw2 = font.width(names[i]) + 12;
				boolean sel = get.getAsInt() == i;
				boolean hov = inView(mx, my) && mx >= sx && mx < sx + pw2 && my >= y + 3 && my < y + 17;
				rr(g, sx, y + 3, pw2, 14, 3, sel ? accent : ui(hov ? 0xFF2C3744 : OFF));
				g.text(font, names[i], sx + 6, y + 6, sel ? 0xFF101418 : TEXT, false);
				sx += pw2 + 3;
			}
		}
		public boolean click(int x, int y, int w, int mx, int my) {
			int sx = x + w - 8 - total();
			for (int i = 0; i < names.length; i++) {
				int pw2 = font.width(names[i]) + 12;
				if (mx >= sx && mx < sx + pw2) { set.accept(i); break; }
				sx += pw2 + 3;
			}
			return false;
		}
	}

	private final class ToggleRow implements Element {
		private final String label;
		private final BooleanSupplier get;
		private final Consumer<Boolean> set;
		private float anim = -1;
		private String blockedId;

		ToggleRow(String label, BooleanSupplier get, Consumer<Boolean> set) {
			this.label = label; this.get = get; this.set = set;
		}

		public int height() { return ROW_H; }
		public String label() { return label; }

		/** Marks this toggle as blocked while the server restricts debug info. */
		ToggleRow blocked(String id) { this.blockedId = id; return this; }

		private boolean isBlocked() { return blockedId != null && ClearCombatClient.CONFIG.isBlocked(blockedId); }

		public void draw(GuiGraphicsExtractor g, int x, int y, int w, int mx, int my, int accent) {
			boolean on = get.getAsBoolean();
			if (anim < 0) anim = on ? 1f : 0f;
			anim += ((on ? 1f : 0f) - anim) * 0.35f;
			boolean hov = inView(mx, my) && mx >= x && mx < x + w && my >= y && my < y + ROW_H;
			rr(g, x, y, w, ROW_H, 3, hov ? ui(ROW_HOVER) : ui(ROW_BG));
			boolean blocked = isBlocked();
			g.text(font, label, x + 8, y + 6, blocked ? MUTED : TEXT, false);
			if (blocked) g.text(font, "blocked by server", x + 8 + font.width(label) + 8, y + 6, 0xFFF0B429, false);
			int sx = x + w - 8 - 28, sy = y + 3;
			rr(g, sx, sy, 28, 14, 7, blocked ? OFF : lerp(OFF, accent, anim));            // pill track
			// On a light accent (e.g. white) a white knob would vanish into the track, so darken it as the switch turns on.
			int rgb = accent & 0xFFFFFF;
			double lum = (0.299 * (rgb >> 16 & 255) + 0.587 * (rgb >> 8 & 255) + 0.114 * (rgb & 255)) / 255.0;
			int knob = lum > 0.7 ? lerp(0xFFFFFF, 0x2A3340, anim) : 0xFFFFFFFF;
			rr(g, sx + 2 + (blocked ? 0 : Math.round(anim * 14)), sy + 2, 10, 10, 5, blocked ? 0xFF8B98A5 : knob); // round knob
		}

		public boolean click(int x, int y, int w, int mx, int my) {
			if (isBlocked()) return false;
			set.accept(!get.getAsBoolean());
			return false; // no drag
		}
	}

	private final class ActionRow implements Element {
		private final String label;
		private final Runnable action;
		ActionRow(String label, Runnable action) { this.label = label; this.action = action; }
		public int height() { return ROW_H; }
		public String label() { return label; }
		public void draw(GuiGraphicsExtractor g, int x, int y, int w, int mx, int my, int accent) {
			boolean hov = inView(mx, my) && mx >= x && mx < x + w && my >= y && my < y + ROW_H;
			rr(g, x, y, w, ROW_H, 3, hov ? ui(ROW_HOVER) : ui(ROW_BG));
			g.text(font, label, x + 8, y + 6, TEXT, false);
			g.text(font, ">", x + w - 8 - font.width(">"), y + 6, accent, false);
		}
		public boolean click(int x, int y, int w, int mx, int my) { action.run(); return false; }
	}

	private final class PositionRow implements Element {
		private final String title;
		private final java.util.function.Supplier<String> get;
		private final Consumer<String> set;
		PositionRow(String title, java.util.function.Supplier<String> get, Consumer<String> set) {
			this.title = title; this.get = get; this.set = set;
		}
		public int height() { return ROW_H; }
		public String label() { return title + " corner"; }
		public void draw(GuiGraphicsExtractor g, int x, int y, int w, int mx, int my, int accent) {
			rr(g, x, y, w, ROW_H, 3, ui(ROW_BG));
			g.text(font, title, x + 8, y + 6, TEXT, false);
			String[] names = {"TL", "TR", "BL", "BR"};
			for (int i = 0; i < 4; i++) {
				int sx = x + w - 8 - (4 * 26 + 3 * 3) + i * 29;
				boolean sel = HudConfig.CORNERS[i].equals(get.get());
				boolean hov = inView(mx, my) && mx >= sx && mx < sx + 26 && my >= y + 3 && my < y + 17;
				rr(g, sx, y + 3, 26, 14, 3, sel ? accent : ui(hov ? 0xFF2C3744 : OFF));
				g.text(font, names[i], sx + (26 - font.width(names[i])) / 2, y + 6, sel ? 0xFF101418 : TEXT, false);
			}
		}
		public boolean click(int x, int y, int w, int mx, int my) {
			for (int i = 0; i < 4; i++) {
				int sx = x + w - 8 - (4 * 26 + 3 * 3) + i * 29;
				if (mx >= sx && mx < sx + 26) { set.accept(HudConfig.CORNERS[i]); break; }
			}
			return false;
		}
	}

	private final class ScaleRow implements Element {
		private int trackX1(int x, int w) { return x + w - 12; }
		private int trackX0(int x, int w) { return trackX1(x, w) - 110; }

		public int height() { return ROW_H; }
		public String label() { return "Scale size"; }

		public void draw(GuiGraphicsExtractor g, int x, int y, int w, int mx, int my, int accent) {
			rr(g, x, y, w, ROW_H, 3, ui(ROW_BG));
			float s = ClearCombatClient.CONFIG.scale;
			g.text(font, "Scale  " + String.format(java.util.Locale.ROOT, "%.2f", s).replaceAll("0+$", "").replaceAll("\\.$", "") + "x", x + 8, y + 6, TEXT, false);
			int x0 = trackX0(x, w), x1 = trackX1(x, w);
			float[] steps = HudConfig.scaleSteps();
			int n = steps.length;
			g.fill(x0, y + 9, x1, y + 11, OFF);
			int idx = nearest(s);
			int kx = x0 + (x1 - x0) * idx / (n - 1);
			g.fill(x0, y + 9, kx, y + 11, accent);
			for (int i = 0; i < n; i++) {
				int tx = x0 + (x1 - x0) * i / (n - 1);
				g.fill(tx, y + 7, tx + 1, y + 13, i <= idx ? accent : OFF);
			}
			rr(g, kx - 3, y + 5, 7, 10, 3, 0xFFFFFFFF);
		}

		private int nearest(float s) {
			int best = 0;
			float[] steps = HudConfig.scaleSteps();
			for (int i = 0; i < steps.length; i++)
				if (Math.abs(steps[i] - s) < Math.abs(steps[best] - s)) best = i;
			return best;
		}

		private void setFrom(int x, int w, int mx) {
			float[] steps = HudConfig.scaleSteps();
			int x0 = trackX0(x, w), x1 = trackX1(x, w), n = steps.length;
			float t = (mx - x0) / (float) (x1 - x0);
			int idx = Math.max(0, Math.min(n - 1, Math.round(t * (n - 1))));
			ClearCombatClient.CONFIG.scale = steps[idx];
		}

		public boolean click(int x, int y, int w, int mx, int my) {
			if (mx < trackX0(x, w) - 8) return false;
			setFrom(x, w, mx);
			return true;
		}

		public void drag(int x, int w, int mx) { setFrom(x, w, mx); }
	}

	private final class SliderRow implements Element {
		private final String title, keywords;
		private final float min, max;
		private final Supplier<Float> get;
		private final Consumer<Float> set;
		private boolean whole;

		SliderRow whole() { this.whole = true; return this; }

		SliderRow(String title, String keywords, float min, float max, Supplier<Float> get, Consumer<Float> set) {
			this.title = title; this.keywords = keywords; this.min = min; this.max = max; this.get = get; this.set = set;
		}

		private int x1(int x, int w) { return x + w - 12; }
		private int x0(int x, int w) { return x1(x, w) - 110; }

		public int height() { return ROW_H; }
		public String label() { return keywords; }

		public void draw(GuiGraphicsExtractor g, int x, int y, int w, int mx, int my, int accent) {
			rr(g, x, y, w, ROW_H, 3, ui(ROW_BG));
			float v = get.get();
			g.text(font, title + "  " + (whole ? String.valueOf(Math.round(v)) : Math.round(v * 100) + "%"), x + 8, y + 6, TEXT, false);
			int a = x0(x, w), b = x1(x, w);
			int kx = a + Math.round((b - a) * (v - min) / (max - min));
			g.fill(a, y + 9, b, y + 11, OFF);
			g.fill(a, y + 9, kx, y + 11, accent);
			rr(g, kx - 4, y + 5, 8, 10, 4, 0xFFFFFFFF);
		}

		private void setFrom(int x, int w, int mx) {
			int a = x0(x, w), b = x1(x, w);
			float t = Math.max(0f, Math.min(1f, (mx - a) / (float) (b - a)));
			set.accept(Math.round((min + t * (max - min)) * 100f) / 100f);
		}

		public boolean click(int x, int y, int w, int mx, int my) {
			if (mx < x0(x, w) - 8) return false;
			setFrom(x, w, mx);
			return true;
		}

		public void drag(int x, int w, int mx) { setFrom(x, w, mx); }
	}

	/** Two-step reset: first click arms it for 4 seconds, second click resets everything. */
	/** One added counter: its icon and name; click to remove it. */
	private final class CounterRow implements Element {
		private final String id;
		CounterRow(String id) { this.id = id; }
		private net.minecraft.world.item.Item item() {
			var rid = Identifier.tryParse(id);
			return rid == null ? net.minecraft.world.item.Items.AIR
					: net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(rid).orElse(net.minecraft.world.item.Items.AIR);
		}
		public int height() { return ROW_H + 2; }
		public void draw(GuiGraphicsExtractor g, int x, int y, int w, int mx, int my, int accent) {
			boolean hov = inView(mx, my) && mx >= x && mx < x + w && my >= y && my < y + height();
			rr(g, x, y, w, height(), 3, hov ? ui(ROW_HOVER) : ui(ROW_BG));
			var it = item();
			g.item(new net.minecraft.world.item.ItemStack(it), x + 6, y + 3);
			g.text(font, new net.minecraft.world.item.ItemStack(it).getHoverName().getString(), x + 28, y + 7, TEXT, false);
			String r = "Remove";
			int rx = x + w - 8 - font.width(r);
			g.text(font, r, rx, y + 7, 0xFFF87171, false);
			// grip: drag the row up or down to change the order
			int gx = rx - 22;
			for (int i = 0; i < 3; i++) g.fill(gx, y + 5 + i * 4, gx + 10, y + 7 + i * 4, counterDrag == this ? accent : MUTED);
		}
		public boolean click(int x, int y, int w, int mx, int my) {
			int rx = x + w - 8 - font.width("Remove");
			if (mx >= rx - 4) { removeCounter(id); return false; }
			counterDrag = this; // grab the row; mouseDragged moves it
			return true;
		}
	}

	/** A search hit for an item: click to give it a counter. */
	private final class ItemAddRow implements Element {
		private final net.minecraft.world.item.Item item;
		ItemAddRow(net.minecraft.world.item.Item item) { this.item = item; }
		public int height() { return ROW_H + 2; }
		public void draw(GuiGraphicsExtractor g, int x, int y, int w, int mx, int my, int accent) {
			boolean hov = inView(mx, my) && mx >= x && mx < x + w && my >= y && my < y + height();
			rr(g, x, y, w, height(), 3, hov ? ui(ROW_HOVER) : ui(ROW_BG));
			var st = new net.minecraft.world.item.ItemStack(item);
			g.item(st, x + 6, y + 3);
			g.text(font, st.getHoverName().getString(), x + 28, y + 7, TEXT, false);
			String r = "Add counter";
			g.text(font, r, x + w - 8 - font.width(r), y + 7, accent, false);
		}
		public boolean click(int x, int y, int w, int mx, int my) { addCounter(item); return false; }
	}

	private final class ResetRow implements Element {
		private long armedAt = 0;

		private boolean armed() { return armedAt != 0 && System.currentTimeMillis() - armedAt < 4000; }

		public int height() { return ROW_H; }
		public String label() { return "Reset all settings to defaults"; }

		public void draw(GuiGraphicsExtractor g, int x, int y, int w, int mx, int my, int accent) {
			boolean hov = inView(mx, my) && mx >= x && mx < x + w && my >= y && my < y + ROW_H;
			boolean armed = armed();
			rr(g, x, y, w, ROW_H, 3, armed ? 0xFFB4443F : (hov ? ui(ROW_HOVER) : ui(ROW_BG)));
			String text = armed ? "Click again to confirm reset" : "Reset all settings to defaults";
			g.text(font, text, x + 8, y + 6, armed ? 0xFFFFFFFF : 0xFFF87171, false);
		}

		public boolean click(int x, int y, int w, int mx, int my) {
			if (armed()) {
				resetEverything();
				armedAt = 0;
			} else {
				armedAt = System.currentTimeMillis();
			}
			return false;
		}
	}

	private void resetEverything() {
		ClearCombatClient.CONFIG.resetToDefaults();
		ClearCombatClient.CONFIG.save();
		for (Identifier id : vanillaIds) {
			Minecraft.getInstance().debugEntries.setStatus(id, DebugScreenEntryStatus.NEVER);
		}
		Minecraft.getInstance().debugEntries.save();
		query = "";
		scroll = 0;
	}

	private final class AccentRow implements Element {
		private final String title, keywords;
		private final IntSupplier get;
		private final IntConsumer set;

		AccentRow(String title, String keywords, IntSupplier get, IntConsumer set) {
			this.title = title; this.keywords = keywords; this.get = get; this.set = set;
		}

		private int startX(int x, int w) { return x + w - 8 - (HudConfig.ACCENTS.length * 16 - 4); }

		public int height() { return ROW_H; }
		public String label() { return keywords; }

		public void draw(GuiGraphicsExtractor g, int x, int y, int w, int mx, int my, int accent) {
			rr(g, x, y, w, ROW_H, 3, ui(ROW_BG));
			g.text(font, title, x + 8, y + 6, TEXT, false);
			int sx = startX(x, w);
			// rainbow button: opens the colour picker
			boolean pickHov = inView(mx, my) && mx >= sx - 26 && mx < sx - 6 && my >= y + 2 && my < y + ROW_H - 2;
			rr(g, sx - 26, y + 3, 20, 14, 3, pickHov ? 0xFFFFFFFF : ui(OFF));
			for (int i = 0; i < 9; i++) g.fill(sx - 24 + i * 2, y + 5, sx - 22 + i * 2, y + 15, 0xFF000000 | net.minecraft.util.Mth.hsvToRgb(i / 9f, 0.85f, 1f));
			for (int i = 0; i < HudConfig.ACCENTS.length; i++) {
				int cx = sx + i * 16;
				int col = 0xFF000000 | HudConfig.ACCENTS[i];
				boolean sel = HudConfig.ACCENTS[i] == get.getAsInt();
				if (sel) rr(g, cx - 2, y + 2, 16, 16, 4, 0xFFFFFFFF);
				rr(g, cx, y + 4, 12, 12, 3, col);
			}
		}

		public boolean click(int x, int y, int w, int mx, int my) {
			int sx = startX(x, w);
			if (mx >= sx - 26 && mx < sx - 6) {
				pending = () -> Minecraft.getInstance().gui.setScreen(new ColorPickerScreen(SettingsScreen.this, title + " color", get, set));
				return false;
			}
			for (int i = 0; i < HudConfig.ACCENTS.length; i++) {
				int cx = sx + i * 16;
				if (mx >= cx - 2 && mx < cx + 14) { set.accept(HudConfig.ACCENTS[i]); break; }
			}
			return false;
		}
	}

	/** Save / Load one of three named setting profiles. */
	private final class ProfileRow implements Element {
		private final int slot;
		private String note = "";
		private long noteAt = 0;

		ProfileRow(int slot) { this.slot = slot; }

		private int bx(int x, int w, int i) { return x + w - 8 - (2 * 40 + 4) + i * 44; }

		public int height() { return ROW_H; }
		public String label() { return "Profile " + HudConfig.PROFILE_NAMES[slot] + " save load"; }

		public void draw(GuiGraphicsExtractor g, int x, int y, int w, int mx, int my, int accent) {
			rr(g, x, y, w, ROW_H, 3, ui(ROW_BG));
			String name = "Profile: " + HudConfig.PROFILE_NAMES[slot];
			g.text(font, name, x + 8, y + 6, TEXT, false);
			boolean fresh = System.currentTimeMillis() - noteAt < 2000;
			String status = fresh ? note : (ClearCombatClient.CONFIG.profileExists(slot) ? "saved" : "empty");
			g.text(font, status, x + 8 + font.width(name) + 8, y + 6, fresh ? accent : MUTED, false);
			String[] names = {"Save", "Load"};
			for (int i = 0; i < 2; i++) {
				int sx = bx(x, w, i);
				boolean hov = inView(mx, my) && mx >= sx && mx < sx + 40 && my >= y + 3 && my < y + 17;
				rr(g, sx, y + 3, 40, 14, 3, ui(hov ? 0xFF2C3744 : OFF));
				g.text(font, names[i], sx + (40 - font.width(names[i])) / 2, y + 6, TEXT, false);
			}
		}

		public boolean click(int x, int y, int w, int mx, int my) {
			HudConfig c = ClearCombatClient.CONFIG;
			if (mx >= bx(x, w, 0) && mx < bx(x, w, 0) + 40) {
				c.saveProfile(slot);
				note = "saved"; noteAt = System.currentTimeMillis();
			} else if (mx >= bx(x, w, 1) && mx < bx(x, w, 1) + 40) {
				note = c.loadProfile(slot) ? "loaded" : "nothing saved yet";
				noteAt = System.currentTimeMillis();
			}
			return false;
		}
	}

	/** A button that shows a key binding; click it, then press the new key (Esc cancels, Backspace unbinds). */
	private final class KeyRow implements Element {
		private final String title, keywords;
		private final Supplier<KeyMapping> mapping;
		KeyRow(String title, String keywords, Supplier<KeyMapping> mapping) {
			this.title = title; this.keywords = keywords; this.mapping = mapping;
		}
		public int height() { return ROW_H; }
		public String label() { return keywords; }
		public void draw(GuiGraphicsExtractor g, int x, int y, int w, int mx, int my, int accent) {
			rr(g, x, y, w, ROW_H, 3, ui(ROW_BG));
			g.text(font, title, x + 8, y + 6, TEXT, false);
			boolean listening = capturing == this;
			String txt = listening ? "press a key..." : mapping.get().getTranslatedKeyMessage().getString();
			int bw = Math.max(70, font.width(txt) + 12);
			int sx = x + w - 8 - bw;
			boolean hov = inView(mx, my) && mx >= sx && mx < sx + bw && my >= y + 3 && my < y + 17;
			rr(g, sx, y + 3, bw, 14, 3, listening ? accent : ui(hov ? 0xFF2C3744 : OFF));
			g.text(font, txt, sx + (bw - font.width(txt)) / 2, y + 6, listening ? 0xFF101418 : TEXT, false);
		}
		public boolean click(int x, int y, int w, int mx, int my) {
			capturing = capturing == this ? null : this;
			return false;
		}
	}
}
