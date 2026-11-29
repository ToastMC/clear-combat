package com.clearcombat;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;
import java.util.Set;

/** Properties-based config: .minecraft/config/clearcombat.properties */
public final class HudConfig {
	/** {id, label, default-on}. Order = order in the settings screen and on the panel. */
	public static final String[][] MODULES = {
			{"fps", "FPS", "true"},
			{"ping", "Ping", "true"},
			{"coords", "Coordinates", "true"},
			{"dimcoords", "Nether/Overworld XYZ", "true"},
			{"chunk", "Chunk", "false"},
			{"facing", "Facing", "false"},
			{"biome", "Biome", "true"},
			{"look", "Yaw / Pitch", "false"},
			{"light", "Light level", "false"},
			{"speed", "Speed", "true"},
			{"memory", "Memory", "false"},
			{"session", "Session timer", "true"},
			{"clock", "Clock", "true"},
			{"armor", "Armor durability", "false"},
			{"tool", "Tool durability", "false"},
			{"blockstate", "Block state (looking at)", "false"},
			{"crop", "Crop growth (looking at)", "false"},
			{"mob", "Mob info (looking at)", "false"},
			{"nearby", "Nearby mobs (32 blocks)", "false"},
			{"effects", "Potion effect timers (own panel)", "true"},
			{"movetag", "Sprint / sneak toggle tag", "true"},
			{"satoverlay", "Saturation shown on the hunger icons (like AppleSkin)", "true"},
			{"death", "Last death location", "false"},
			{"compass", "Compass bar", "false"},
			{"armoricons", "Armor + offhand icons", "true"},
			{"potiontypes", "Potion types + counts (bottom right)", "true"},
			{"cps", "CPS counter", "false"},
			{"reach", "Last hit distance + combo", "false"},
	};

	/** Movable panels. */
	public static final String[] PANELS = {"stats", "armor", "effects", "compass", "potiontypes", "movetag"};

	public static final String[] PROFILE_NAMES = {"PvP", "Building", "Minimal"};

	/** Debug lines, shown on the HUD panel when enabled. {id, label, default-on} */
	public static final String[][] DEBUG = {
			{"dbg_target", "Targeted block", "false"},
			{"dbg_entity", "Targeted entity", "false"},
			{"dbg_state", "Player state", "false"},
			{"dbg_velocity", "Velocity vector", "false"},
			{"dbg_ticks", "Ticks / world time", "false"},
	};

	public static final String[] CORNERS = {"top-left", "top-right", "bottom-left", "bottom-right"};
	/**
	 * The HUD scale steps that actually look different. Text is drawn at whole screen pixels per font pixel, so steps are
	 * whole pixel sizes (1, 2, 3 ...) expressed as a multiple of your GUI scale, from about 0.5x to 3x.
	 */
	public static float[] scaleSteps() {
		double g = 2.0;
		try { g = Math.max(1.0, Minecraft.getInstance().getWindow().getGuiScale()); } catch (Throwable ignored) {}
		int lo = Math.max(1, (int) Math.ceil(0.5 * g));
		int hi = Math.max(lo + 2, (int) Math.floor(3.0 * g));
		float[] out = new float[hi - lo + 1];
		for (int k = lo; k <= hi; k++) out[k - lo] = (float) (k / g);
		return out;
	}
	public static final int[] ACCENTS = {0x5EEAD4, 0x60A5FA, 0xA78BFA, 0xF472B6, 0xFB923C, 0xFACC15, 0x4ADE80, 0xF87171, 0xE6EDF3};
	public static final String[] ACCENT_NAMES = {"Teal", "Blue", "Violet", "Pink", "Orange", "Yellow", "Green", "Red", "White"};

	public boolean enabled = true;
	/** Master switch: off turns every feature of the mod off (settings stay saved). */
	public boolean modEnabled = true;
	/** true = 24-hour (military) clock, false = 12-hour with AM/PM. */
	public boolean clock24 = true;
	public float scale = 1.0f;
	public int accent = ACCENTS[0];
	public String corner = "top-left";
	/** 0 = solid, higher = more see-through. */
	public float uiClearness = 0.05f;
	public float hudClearness = 0.4f;
	/** How dark the backdrop behind the settings UI is (0 = none). */
	public float overlayDim = 0.6f;
	public boolean textShadow = false;
	public boolean fadeIdle = false;
	public boolean adaptiveText = true;
	// ---- customization (HUD look, counters, settings UI)
	public boolean textOutline = false;
	public boolean cntHideZero = false;
	public boolean cntLow = false;
	public int rowSpacing = 11;
	public int panelPad = 5;
	public int accentStyle = 0;
	public int cntGap = 3;
	public int cntOffsetX = 0;
	public int cntOffsetY = 0;
	public int cntAlign = 0;
	public int cntFormat = 0;
	public int cntLowAt = 8;
	public int compassWidth = 150;
	public int uiWidth = 400;
	public int uiHeight = 330;
	public float hudOpacity = 1.0f;
	public float uiRound = 1.0f;
	public int panelColor = 0x101418;
	public int colorBad = 0xF87171;
	public int colorWarn = 0xF0B429;
	public int colorGood = 0x4ADE80;
	public int uiPanelColor = 0x121820;
	public int uiRowColor = 0x1A212A;
	public int uiTextColor = 0xE6EDF3;
	public boolean flightScroll = true;
	public float flightMult = 1.0f;
	/** Ignore the mouse wheel in game (no hotbar scrolling). */
	public boolean noScroll = false;
	/** Dark vanilla menus (recoloured while textures load; applied on resource reload). */
	public boolean darkMode = false;
	/** Mouse Tweaks style inventory helpers. */
	public boolean mtRmb = true, mtLmbItem = true, mtLmbNoItem = true, mtWheel = true;
	public boolean mtLastToFirst = true, mtInvertScroll = false, mtPositionAware = false, mtScrollProportional = true;
	/** Remove distance fog. */
	public boolean noFog = false;
	public boolean shulkerPreview = true;
	public boolean shulkerNeedsShift = true;
	/** Hold Ctrl over an inventory item to freeze its tooltip where it is. */
	public boolean lockTooltip = true;
	public boolean fullbright = false;
	public boolean lowFire = false;
	public float lowFireAmount = 0.3f;
	/** Armor + offhand icons default to the left of the hotbar instead of the right. */
	public boolean armorLeft = false;
	/** Opacity of the hotbar frame (1 = vanilla). */
	public float hotbarAlpha = 1.0f;
	/** Replace the boxed selection frame with a soft highlight over the selected slot. */
	public boolean cleanSelection = false;
	/** Dark mode also darkens the hotbar frame. */
	public boolean darkHotbar = true;
	/** Items (registry ids) with their own counter next to the built-in ones. */
	public final java.util.List<String> customCounters = new java.util.ArrayList<>();
	public static final int MAX_CUSTOM = 8;
	public boolean armorWarn = true;
	public float armorWarnPct = 15f;
	public boolean hideTotemParticles = false, hideExplosionParticles = false, hideEffectParticles = false, noHurtTilt = false;
	public float particleAmount = 1f;
	public boolean smallPop = false;
	public float popScale = 0.5f;
	public boolean smallTotem = false;
	public float totemScale = 0.5f;
	public boolean lowShield = false;
	public float lowShieldAmount = 0.25f;
	public boolean itemBoxes = false;
	public float zoomLevel = 3.0f;
	public boolean smoothZoom = true;
	public boolean scrollZoom = true;
	public boolean hideInMenus = false;
	public boolean hideSpectate = true;
	public int labelColor = 0x8B98A5;
	public int valueColor = 0xE6EDF3;
	/** Panel id -> {x, y} as a fraction of the screen. Missing = default spot. */
	public final Map<String, float[]> positions = new LinkedHashMap<>();
	private final Map<String, Boolean> modules = new LinkedHashMap<>();

	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("clearcombat.properties");

	public HudConfig() {
		for (String[] m : MODULES) modules.put(m[0], Boolean.parseBoolean(m[2]));
		for (String[] m : DEBUG) modules.put(m[0], Boolean.parseBoolean(m[2]));
	}

	/** Puts every setting back to its default value (does not save). */
	public void resetToDefaults() {
		enabled = true;
		clock24 = true;
		scale = 1.0f;
		accent = ACCENTS[0];
		corner = "top-left";
		uiClearness = 0.05f;
		hudClearness = 0.4f;
		overlayDim = 0.6f;
		textShadow = false;
		fadeIdle = false;
		adaptiveText = true;
		textOutline = false;
		cntHideZero = false;
		cntLow = false;
		rowSpacing = 11;
		panelPad = 5;
		accentStyle = 0;
		cntGap = 3;
		cntOffsetX = 0;
		cntOffsetY = 0;
		cntAlign = 0;
		cntFormat = 0;
		cntLowAt = 8;
		compassWidth = 150;
		uiWidth = 400;
		uiHeight = 330;
		hudOpacity = 1.0f;
		uiRound = 1.0f;
		panelColor = 0x101418;
		colorBad = 0xF87171;
		colorWarn = 0xF0B429;
		colorGood = 0x4ADE80;
		uiPanelColor = 0x121820;
		uiRowColor = 0x1A212A;
		uiTextColor = 0xE6EDF3;
		flightScroll = true;
		flightMult = 1.0f;
		noScroll = false;
		darkMode = false;
		mtRmb = mtLmbItem = mtLmbNoItem = mtWheel = true;
		mtLastToFirst = true; mtInvertScroll = false; mtPositionAware = false; mtScrollProportional = true;
		noFog = false;
		shulkerPreview = true;
		shulkerNeedsShift = true;
		lockTooltip = true;
		fullbright = false;
		lowFire = false;
		lowFireAmount = 0.3f;
		armorLeft = false;
		hotbarAlpha = 1.0f;
		cleanSelection = false;
		darkHotbar = true;
		customCounters.clear();
		armorWarn = true;
		armorWarnPct = 15f;
		hideTotemParticles = hideExplosionParticles = hideEffectParticles = noHurtTilt = false;
		particleAmount = 1f;
		smallPop = false;
		popScale = 0.5f;
		smallTotem = false;
		totemScale = 0.5f;
		lowShield = false;
		lowShieldAmount = 0.25f;
		itemBoxes = false;
		zoomLevel = 3.0f;
		smoothZoom = true;
		scrollZoom = true;
		hideInMenus = false;
		hideSpectate = true;
		labelColor = 0x8B98A5;
		valueColor = 0xE6EDF3;
		positions.clear();
		for (String[] m : MODULES) modules.put(m[0], Boolean.parseBoolean(m[2]));
		for (String[] m : DEBUG) modules.put(m[0], Boolean.parseBoolean(m[2]));
	}

	/**
	 * Info that vanilla's F3 screen hides when the server turns on "reduced debug info".
	 * We hide the same things from the HUD so the mod can't be used to get around that server rule.
	 */
	public static final Set<String> RESTRICTED = Set.of(
			"coords", "dimcoords", "chunk", "biome", "light", "blockstate", "crop", "mob", "dbg_target", "dbg_entity",
			"death");

	public static boolean serverRestricts() {
		try {
			return Minecraft.getInstance().showOnlyReducedInfo();
		} catch (Throwable t) {
			return false;
		}
	}

	/** True if this module is switched on by the user but blocked by the server's reduced-debug-info rule. */
	public boolean isBlocked(String id) {
		return serverRestricts() && RESTRICTED.contains(id);
	}

	/** Switched on by the user AND allowed by the server. */
	public boolean active(String id) {
		return on(id) && !isBlocked(id);
	}

	public boolean on(String id) { return modules.getOrDefault(id, false); }
	public void toggle(String id) { modules.put(id, !on(id)); }
	public void set(String id, boolean v) { modules.put(id, v); }

	private static Path profileFile(int slot) {
		return FabricLoader.getInstance().getConfigDir().resolve("clearcombat-profile-" + slot + ".properties");
	}

	public boolean profileExists(int slot) { return Files.exists(profileFile(slot)); }

	public void saveProfile(int slot) { write(profileFile(slot), toProps()); }

	/** Loads a saved profile on top of the current settings. */
	public boolean loadProfile(int slot) {
		Properties p = read(profileFile(slot));
		if (p == null) return false;
		boolean master = modEnabled; // a profile never switches the whole mod on or off
		fromProps(p);
		modEnabled = master;
		save();
		return true;
	}

	/** Settings saved under an earlier name of the mod (cleanhud*, pristinepvp*) are copied over once, so nothing is lost. */
	private static void migrateOldFiles() {
		try {
			Path dir = FILE.getParent();
			for (String old : new String[] {"pristinepvp", "cleanhud"}) {
				Path oldMain = dir.resolve(old + ".properties");
				if (!Files.exists(FILE) && Files.exists(oldMain)) Files.copy(oldMain, FILE);
				for (int i = 0; i < 8; i++) {
					Path oldP = dir.resolve(old + "-profile-" + i + ".properties");
					if (Files.exists(oldP) && !Files.exists(profileFile(i))) Files.copy(oldP, profileFile(i));
				}
			}
		} catch (IOException ignored) { }
	}

	public void load() {
		migrateOldFiles();
		if (!Files.exists(FILE)) { save(); return; }
		Properties p = read(FILE);
		if (p != null) fromProps(p);
	}

	public void save() { write(FILE, toProps()); }

	private static Properties read(Path file) {
		if (!Files.exists(file)) return null;
		Properties p = new Properties();
		try (Reader r = Files.newBufferedReader(file)) {
			p.load(r);
			return p;
		} catch (IOException e) {
			ClearCombatClient.LOGGER.warn("Could not read " + file, e);
			return null;
		}
	}

	private static void write(Path file, Properties p) {
		// write to a temp file first, then swap it in, so a crash mid-write can never leave a half-written config
		Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
		try {
			try (Writer w = Files.newBufferedWriter(tmp)) {
				p.store(w, "Clear Combat. Easier to edit in-game (default key backslash). corner = top-left | top-right | bottom-left | bottom-right.");
			}
			try {
				Files.move(tmp, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE);
			} catch (java.nio.file.AtomicMoveNotSupportedException e) {
				Files.move(tmp, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
			}
		} catch (IOException e) {
			ClearCombatClient.LOGGER.warn("Could not write " + file, e);
		}
	}

	private static boolean readB(Properties p, String key, boolean def) {
		String v = p.getProperty(key);
		return v == null ? def : Boolean.parseBoolean(v);
	}

	private static int readColor(Properties p, String key, int def) {
		try { return Integer.parseInt(p.getProperty(key, String.format("%06X", def)).replace("#", ""), 16) & 0xFFFFFF; }
		catch (NumberFormatException e) { return def; }
	}

	private void fromProps(Properties p) {
		enabled = readB(p, "enabled", enabled);
		modEnabled = readB(p, "modEnabled", modEnabled);
		clock24 = readB(p, "clock24", clock24);
		textShadow = readB(p, "textShadow", textShadow);
		fadeIdle = readB(p, "fadeIdle", fadeIdle);
		adaptiveText = readB(p, "adaptiveText", adaptiveText);
		textOutline = readB(p, "textOutline", textOutline);
		cntHideZero = readB(p, "cntHideZero", cntHideZero);
		cntLow = readB(p, "cntLow", cntLow);
		rowSpacing = (int) readF(p, "rowSpacing", rowSpacing, 9f, 18f);
		panelPad = (int) readF(p, "panelPad", panelPad, 2f, 10f);
		accentStyle = (int) readF(p, "accentStyle", accentStyle, 0f, 3f);
		cntGap = (int) readF(p, "cntGap", cntGap, 0f, 16f);
		cntOffsetX = (int) readF(p, "cntOffsetX", cntOffsetX, -200f, 200f);
		cntOffsetY = (int) readF(p, "cntOffsetY", cntOffsetY, -100f, 100f);
		cntAlign = (int) readF(p, "cntAlign", cntAlign, 0f, 2f);
		cntFormat = (int) readF(p, "cntFormat", cntFormat, 0f, 2f);
		cntLowAt = (int) readF(p, "cntLowAt", cntLowAt, 1f, 64f);
		compassWidth = (int) readF(p, "compassWidth", compassWidth, 100f, 300f);
		uiWidth = (int) readF(p, "uiWidth", uiWidth, 300f, 600f);
		uiHeight = (int) readF(p, "uiHeight", uiHeight, 240f, 500f);
		hudOpacity = readF(p, "hudOpacity", hudOpacity, 0.2f, 1f);
		uiRound = readF(p, "uiRound", uiRound, 0f, 2f);
		panelColor = readColor(p, "panelColor", panelColor);
		colorBad = readColor(p, "colorBad", colorBad);
		colorWarn = readColor(p, "colorWarn", colorWarn);
		colorGood = readColor(p, "colorGood", colorGood);
		uiPanelColor = readColor(p, "uiPanelColor", uiPanelColor);
		uiRowColor = readColor(p, "uiRowColor", uiRowColor);
		uiTextColor = readColor(p, "uiTextColor", uiTextColor);
		flightScroll = readB(p, "flightScroll", flightScroll);
		flightMult = readF(p, "flightMult", flightMult, 0.25f, 50f);
		noScroll = readB(p, "noScroll", noScroll);
		darkMode = readB(p, "darkMode", darkMode);
		mtRmb = readB(p, "mtRmb", mtRmb);
		mtLmbItem = readB(p, "mtLmbItem", mtLmbItem);
		mtLmbNoItem = readB(p, "mtLmbNoItem", mtLmbNoItem);
		mtWheel = readB(p, "mtWheel", mtWheel);
		mtLastToFirst = readB(p, "mtLastToFirst", mtLastToFirst);
		mtInvertScroll = readB(p, "mtInvertScroll", mtInvertScroll);
		mtPositionAware = readB(p, "mtPositionAware", mtPositionAware);
		mtScrollProportional = readB(p, "mtScrollProportional", mtScrollProportional);
		noFog = readB(p, "noFog", noFog);
		shulkerPreview = readB(p, "shulkerPreview", shulkerPreview);
		shulkerNeedsShift = readB(p, "shulkerNeedsShift", shulkerNeedsShift);
		lockTooltip = readB(p, "lockTooltip", lockTooltip);
		fullbright = readB(p, "fullbright", fullbright);
		lowFire = readB(p, "lowFire", lowFire);
		lowFireAmount = readF(p, "lowFireAmount", lowFireAmount, 0f, 0.6f);
		armorLeft = readB(p, "armorLeft", armorLeft);
		hotbarAlpha = readF(p, "hotbarAlpha", hotbarAlpha, 0f, 1f);
		cleanSelection = readB(p, "cleanSelection", cleanSelection);
		darkHotbar = readB(p, "darkHotbar", darkHotbar);
		customCounters.clear();
		for (String id : p.getProperty("customCounters", "").split(",")) {
			id = id.trim();
			if (!id.isEmpty() && customCounters.size() < MAX_CUSTOM && !customCounters.contains(id)) customCounters.add(id);
		}
		armorWarn = readB(p, "armorWarn", armorWarn);
		armorWarnPct = readF(p, "armorWarnPct", armorWarnPct, 1f, 50f);
		hideTotemParticles = readB(p, "hideTotemParticles", hideTotemParticles);
		hideExplosionParticles = readB(p, "hideExplosionParticles", hideExplosionParticles);
		hideEffectParticles = readB(p, "hideEffectParticles", hideEffectParticles);
		noHurtTilt = readB(p, "noHurtTilt", noHurtTilt);
		particleAmount = readF(p, "particleAmount", particleAmount, 0f, 1f);
		smallPop = readB(p, "smallPop", smallPop);
		popScale = readF(p, "popScale", popScale, 0.2f, 1f);
		smallTotem = readB(p, "smallTotem", smallTotem);
		totemScale = readF(p, "totemScale", totemScale, 0.2f, 1f);
		lowShield = readB(p, "lowShield", lowShield);
		lowShieldAmount = readF(p, "lowShieldAmount", lowShieldAmount, 0f, 0.6f);
		itemBoxes = readB(p, "itemBoxes", itemBoxes);
		smoothZoom = readB(p, "smoothZoom", smoothZoom);
		scrollZoom = readB(p, "scrollZoom", scrollZoom);
		zoomLevel = readF(p, "zoomLevel", zoomLevel, 1.5f, 50f);
		hideInMenus = readB(p, "hideInMenus", hideInMenus);
		hideSpectate = readB(p, "hideSpectate", hideSpectate);
		labelColor = readColor(p, "labelColor", labelColor);
		valueColor = readColor(p, "valueColor", valueColor);
		for (String[][] group : new String[][][] {MODULES, DEBUG}) {
			for (String[] m : group) {
				String v = p.getProperty(m[0]);
				if (v != null) modules.put(m[0], Boolean.parseBoolean(v));
			}
		}
		String c = p.getProperty("corner", corner).trim().toLowerCase();
		corner = java.util.Arrays.asList(CORNERS).contains(c) ? c : "top-left";
		uiClearness = readF(p, "uiClearness", uiClearness, 0f, 0.7f);
		hudClearness = readF(p, "hudClearness", hudClearness, 0f, 1.0f);
		overlayDim = readF(p, "overlayDim", overlayDim, 0f, 0.85f);
		scale = readF(p, "scale", scale, 0.5f, 3f);
		accent = readColor(p, "accent", accent);

		positions.clear();
		for (String id : PANELS) {
			String v = p.getProperty("pos." + id);
			if (v == null) continue;
			String[] parts = v.split(",");
			try {
				positions.put(id, new float[] {
						Math.max(0f, Math.min(1f, Float.parseFloat(parts[0].trim()))),
						Math.max(0f, Math.min(1f, Float.parseFloat(parts[1].trim())))});
			} catch (RuntimeException ignored) {}
		}

	}

	private Properties toProps() {
		Properties p = new Properties();
		p.setProperty("enabled", "" + enabled);
		p.setProperty("modEnabled", "" + modEnabled);
		p.setProperty("clock24", "" + clock24);
		p.setProperty("textShadow", "" + textShadow);
		p.setProperty("fadeIdle", "" + fadeIdle);
		p.setProperty("adaptiveText", "" + adaptiveText);
		p.setProperty("textOutline", "" + textOutline);
		p.setProperty("cntHideZero", "" + cntHideZero);
		p.setProperty("cntLow", "" + cntLow);
		p.setProperty("rowSpacing", "" + rowSpacing);
		p.setProperty("panelPad", "" + panelPad);
		p.setProperty("accentStyle", "" + accentStyle);
		p.setProperty("cntGap", "" + cntGap);
		p.setProperty("cntOffsetX", "" + cntOffsetX);
		p.setProperty("cntOffsetY", "" + cntOffsetY);
		p.setProperty("cntAlign", "" + cntAlign);
		p.setProperty("cntFormat", "" + cntFormat);
		p.setProperty("cntLowAt", "" + cntLowAt);
		p.setProperty("compassWidth", "" + compassWidth);
		p.setProperty("uiWidth", "" + uiWidth);
		p.setProperty("uiHeight", "" + uiHeight);
		p.setProperty("hudOpacity", "" + hudOpacity);
		p.setProperty("uiRound", "" + uiRound);
		p.setProperty("panelColor", String.format("%06X", panelColor));
		p.setProperty("colorBad", String.format("%06X", colorBad));
		p.setProperty("colorWarn", String.format("%06X", colorWarn));
		p.setProperty("colorGood", String.format("%06X", colorGood));
		p.setProperty("uiPanelColor", String.format("%06X", uiPanelColor));
		p.setProperty("uiRowColor", String.format("%06X", uiRowColor));
		p.setProperty("uiTextColor", String.format("%06X", uiTextColor));
		p.setProperty("flightScroll", "" + flightScroll);
		p.setProperty("flightMult", "" + flightMult);
		p.setProperty("noScroll", "" + noScroll);
		p.setProperty("darkMode", "" + darkMode);
		p.setProperty("mtRmb", "" + mtRmb);
		p.setProperty("mtLmbItem", "" + mtLmbItem);
		p.setProperty("mtLmbNoItem", "" + mtLmbNoItem);
		p.setProperty("mtWheel", "" + mtWheel);
		p.setProperty("mtLastToFirst", "" + mtLastToFirst);
		p.setProperty("mtInvertScroll", "" + mtInvertScroll);
		p.setProperty("mtPositionAware", "" + mtPositionAware);
		p.setProperty("mtScrollProportional", "" + mtScrollProportional);
		p.setProperty("noFog", "" + noFog);
		p.setProperty("shulkerPreview", "" + shulkerPreview);
		p.setProperty("shulkerNeedsShift", "" + shulkerNeedsShift);
		p.setProperty("lockTooltip", "" + lockTooltip);
		p.setProperty("fullbright", "" + fullbright);
		p.setProperty("lowFire", "" + lowFire);
		p.setProperty("lowFireAmount", "" + lowFireAmount);
		p.setProperty("armorLeft", "" + armorLeft);
		p.setProperty("hotbarAlpha", "" + hotbarAlpha);
		p.setProperty("cleanSelection", "" + cleanSelection);
		p.setProperty("darkHotbar", "" + darkHotbar);
		p.setProperty("customCounters", String.join(",", customCounters));
		p.setProperty("armorWarn", "" + armorWarn);
		p.setProperty("armorWarnPct", "" + armorWarnPct);
		p.setProperty("hideTotemParticles", "" + hideTotemParticles);
		p.setProperty("hideExplosionParticles", "" + hideExplosionParticles);
		p.setProperty("hideEffectParticles", "" + hideEffectParticles);
		p.setProperty("noHurtTilt", "" + noHurtTilt);
		p.setProperty("particleAmount", "" + particleAmount);
		p.setProperty("smallPop", "" + smallPop);
		p.setProperty("popScale", "" + popScale);
		p.setProperty("smallTotem", "" + smallTotem);
		p.setProperty("totemScale", "" + totemScale);
		p.setProperty("lowShield", "" + lowShield);
		p.setProperty("lowShieldAmount", "" + lowShieldAmount);
		p.setProperty("itemBoxes", "" + itemBoxes);
		p.setProperty("smoothZoom", "" + smoothZoom);
		p.setProperty("scrollZoom", "" + scrollZoom);
		p.setProperty("zoomLevel", "" + zoomLevel);
		p.setProperty("hideInMenus", "" + hideInMenus);
		p.setProperty("hideSpectate", "" + hideSpectate);
		p.setProperty("labelColor", String.format("%06X", labelColor));
		p.setProperty("valueColor", String.format("%06X", valueColor));
		for (String[] m : MODULES) p.setProperty(m[0], "" + on(m[0]));
		for (String[] m : DEBUG) p.setProperty(m[0], "" + on(m[0]));
		p.setProperty("scale", "" + scale);
		p.setProperty("accent", String.format("%06X", accent));
		p.setProperty("corner", corner);
		p.setProperty("uiClearness", "" + uiClearness);
		p.setProperty("hudClearness", "" + hudClearness);
		p.setProperty("overlayDim", "" + overlayDim);
		for (Map.Entry<String, float[]> e : positions.entrySet()) {
			p.setProperty("pos." + e.getKey(), e.getValue()[0] + "," + e.getValue()[1]);
		}
		return p;
	}

	private static float readF(Properties p, String key, float def, float lo, float hi) {
		try { float v = Float.parseFloat(p.getProperty(key, "" + def)); return Float.isFinite(v) ? Math.max(lo, Math.min(hi, v)) : def; }
		catch (NumberFormatException e) { return def; }
	}
}
