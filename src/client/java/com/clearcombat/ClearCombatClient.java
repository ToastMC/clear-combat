package com.clearcombat;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.rendering.v1.ClientTooltipComponentCallback;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.GameType;
import net.minecraft.client.Minecraft;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ClearCombatClient implements ClientModInitializer {
	public static final String MOD_ID = "clearcombat";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
	public static final HudConfig CONFIG = new HudConfig();
	// compiled once: tooltips are rebuilt every frame while hovering an item
	private static final java.util.regex.Pattern CONTENTS_LINE = java.util.regex.Pattern.compile("\\d+ x .+|and \\d+ more\\.\\.\\.");
	private static final java.util.regex.Pattern COMPONENT_LINE = java.util.regex.Pattern.compile("\\d+ component\\(s\\)");

	private static KeyMapping toggleKey;
	private static KeyMapping reloadKey;
	private static KeyMapping settingsKey;
	private static KeyMapping zoomKey;
	private static KeyMapping gamemodeKey;
	private static KeyMapping fullbrightKey;

	public static KeyMapping fullbrightMapping() { return fullbrightKey; }
	private static KeyMapping freelookKey;
	public static KeyMapping freelookMapping() { return freelookKey; }
	public static KeyMapping zoomMapping() { return zoomKey; }
	public static KeyMapping gamemodeMapping() { return gamemodeKey; }

	/** Sends /gamemode to flip between creative and survival. Only works where cheats / operator rights are on. */
	public static void toggleGamemode(Minecraft mc) {
		if (mc.player == null || mc.gameMode == null || mc.getConnection() == null) return;
		boolean creative = mc.gameMode.getPlayerMode() == GameType.CREATIVE;
		mc.getConnection().sendCommand("gamemode " + (creative ? "survival" : "creative"));
	}

	private static boolean keysChecked;

	/**
	 * Early test builds used key numbers from an older numbering, which the game shows as "key.keyboard.342" and cannot press.
	 * Those saved bindings are put back to the default key once; keys you chose yourself are left alone.
	 */
	private static void repairOldKeys(Minecraft mc) {
		KeyMapping[] all = {toggleKey, reloadKey, settingsKey, zoomKey, freelookKey, gamemodeKey, fullbrightKey};
		boolean changed = false;
		for (KeyMapping m : all) {
			if (m != null && m.saveString().matches("key\\.keyboard\\.\\d+")) {
				m.setKey(m.getDefaultKey());
				changed = true;
			}
		}
		if (changed) {
			KeyMapping.resetMapping();
			mc.options.save();
		}
	}

	@Override
	public void onInitializeClient() {
		CONFIG.load();

		KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"));
		toggleKey = KeyMappingHelper.registerKeyMapping(
				new KeyMapping("key.clearcombat.toggle", com.mojang.blaze3d.platform.InputConstants.KEY_RSHIFT, category));
		reloadKey = KeyMappingHelper.registerKeyMapping(
				new KeyMapping("key.clearcombat.reload", com.mojang.blaze3d.platform.InputConstants.KEY_F7, category));
		settingsKey = KeyMappingHelper.registerKeyMapping(
				new KeyMapping("key.clearcombat.settings", com.mojang.blaze3d.platform.InputConstants.KEY_BACKSLASH, category));
		zoomKey = KeyMappingHelper.registerKeyMapping(
				new KeyMapping("key.clearcombat.zoom", com.mojang.blaze3d.platform.InputConstants.KEY_C, category));

		freelookKey = KeyMappingHelper.registerKeyMapping(
				new KeyMapping("key.clearcombat.freelook", com.mojang.blaze3d.platform.InputConstants.KEY_LALT, category));

		gamemodeKey = KeyMappingHelper.registerKeyMapping(
				new KeyMapping("key.clearcombat.gamemode", com.mojang.blaze3d.platform.InputConstants.KEY_G, category));

		fullbrightKey = KeyMappingHelper.registerKeyMapping(
				new KeyMapping("key.clearcombat.fullbright", com.mojang.blaze3d.platform.InputConstants.KEY_H, category));

		// Shulker box preview: draw the contents grid, and hide vanilla's plain-text item list so it isn't shown twice.
		ClientTooltipComponentCallback.EVENT.register(data ->
				data instanceof ShulkerTooltipData d ? new ShulkerClientTooltip(d) : null);
		ItemTooltipCallback.EVENT.register((stack, ctx, flag, lines) -> {
			if (!CONFIG.modEnabled) return;
			// vanilla's plain-text contents list ("1 x Item ... and 3 more...") is never shown, preview on or off
			boolean box = stack.getItem() instanceof net.minecraft.world.item.BlockItem bi
					&& bi.getBlock() instanceof net.minecraft.world.level.block.ShulkerBoxBlock;
			if (!box && !stack.has(net.minecraft.core.component.DataComponents.CONTAINER)) return;
			lines.removeIf(l -> (l.getContents() instanceof TranslatableContents tc && tc.getKey().startsWith("container.shulkerBox."))
					|| CONTENTS_LINE.matcher(l.getString()).matches());
			if (CONFIG.shulkerPreview && ShulkerTooltipData.of(stack) != null) {
				boolean shift = com.mojang.blaze3d.platform.InputConstants.isKeyDown(com.mojang.blaze3d.platform.InputConstants.KEY_LSHIFT)
						|| com.mojang.blaze3d.platform.InputConstants.isKeyDown(com.mojang.blaze3d.platform.InputConstants.KEY_RSHIFT);
				if (CONFIG.shulkerNeedsShift && !shift) {
					lines.add(Component.literal("Hold Shift to preview contents").withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
				}
			}
		});

		// While the shulker preview grid is showing, hide the extra detail lines under it (mod name, item id, component count).
		// Registered in a late phase so lines added by other mods have already been added.
		Identifier lateTooltip = Identifier.fromNamespaceAndPath(MOD_ID, "late_tooltip");
		ItemTooltipCallback.EVENT.addPhaseOrdering(net.fabricmc.fabric.api.event.Event.DEFAULT_PHASE, lateTooltip);
		ItemTooltipCallback.EVENT.register(lateTooltip, (stack, ctx, flag, lines) -> {
			if (!CONFIG.modEnabled || !CONFIG.shulkerPreview || ShulkerTooltipData.of(stack) == null) return;
			boolean shift = com.mojang.blaze3d.platform.InputConstants.isKeyDown(com.mojang.blaze3d.platform.InputConstants.KEY_LSHIFT)
					|| com.mojang.blaze3d.platform.InputConstants.isKeyDown(com.mojang.blaze3d.platform.InputConstants.KEY_RSHIFT);
			if (CONFIG.shulkerNeedsShift && !shift) return; // preview not showing, leave the tooltip alone
			var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem());
			String modName = net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer(id.getNamespace())
					.map(c -> c.getMetadata().getName()).orElse(id.getNamespace());
			lines.removeIf(l -> {
				String t = l.getString();
				return t.equals(id.toString()) || t.equals(modName) || COMPONENT_LINE.matcher(t).matches();
			});
		});

		AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			if (CONFIG.modEnabled && level.isClientSide()) HudStats.onAttack(player, entity);
			return InteractionResult.PASS;
		});

		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (!keysChecked) { keysChecked = true; repairOldKeys(mc); }
			if (!CONFIG.modEnabled) {
				// master switch off: only the settings key (and the reload key) still work, so the mod can be switched back on
				FlightSpeed.tick(mc);
				FreeLook.tick(mc, false);
				Zoom.setHeld(false);
				while (gamemodeKey.consumeClick()) { }
				while (fullbrightKey.consumeClick()) { }
				while (toggleKey.consumeClick()) { }
				while (freelookKey.consumeClick()) { }
				while (zoomKey.consumeClick()) { }
				while (settingsKey.consumeClick()) {
					if (mc.player != null) mc.gui.setScreen(new SettingsScreen());
				}
				while (reloadKey.consumeClick()) CONFIG.load();
				return;
			}
			HudStats.tick(mc);
			FlightSpeed.tick(mc);
			FreeLook.tick(mc, freelookKey.isDown());
			Zoom.setHeld(zoomKey.isDown() && mc.gui.screen() == null && mc.player != null);
			while (gamemodeKey.consumeClick()) toggleGamemode(mc);
			while (fullbrightKey.consumeClick()) {
				CONFIG.fullbright = !CONFIG.fullbright;
				CONFIG.save();
				if (mc.player != null) mc.player.sendSystemMessage(Component.literal("[Clear Combat] Fullbright " + (CONFIG.fullbright ? "on" : "off")));
			}
			while (toggleKey.consumeClick()) {
				CONFIG.enabled = !CONFIG.enabled;
				CONFIG.save();
			}
			while (settingsKey.consumeClick()) {
				if (mc.player != null) mc.gui.setScreen(new SettingsScreen());
			}
			while (reloadKey.consumeClick()) {
				CONFIG.load();
				LOGGER.info("Config reloaded");
			}
		});

		MouseTweaks.init();

		// hide vanilla's effect icons while the custom effects panel is on (and the HUD itself is showing)
		HudElementRegistry.replaceElement(VanillaHudElements.MOB_EFFECTS, vanilla -> (g, delta) -> {
			if (CONFIG.modEnabled && CONFIG.enabled && CONFIG.on("effects")) return;
			vanilla.extractRenderState(g, delta);
		});

		HudElementRegistry.attachElementAfter(
				VanillaHudElements.CHAT,
				Identifier.fromNamespaceAndPath(MOD_ID, "overlay"),
				HudRenderer.INSTANCE::draw);
		LOGGER.info("Clear Combat loaded");
	}
}
