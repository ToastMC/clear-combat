package com.clearcombat;

import com.clearcombat.mixin.AbstractContainerScreenAccessor;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.FurnaceResultSlot;
import net.minecraft.world.inventory.MerchantResultSlot;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.BundleItem;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Inventory mouse helpers whose behaviour follows the Mouse Tweaks mod by YaLTeR (BSD-3-Clause, see NOTICE.md):
 * <ul>
 * <li>RMB drag: with a stack on the cursor, drag over slots to drop one item into each.</li>
 * <li>LMB drag without an item + Shift: quick-move every slot you drag over.</li>
 * <li>LMB drag with an item: pick up matching items from every slot you drag over (Shift: quick-move them).</li>
 * <li>Mouse wheel over a slot: move items between the container and your inventory, one at a time.</li>
 * </ul>
 */
public final class MouseTweaks {
	private static final int LEFT = 1;  // SDL button ids used by the 26.x mouse events
	private static final int RIGHT = 3;

	private static Screen openScreen;
	private static AbstractContainerScreen<?> screen;
	private static AbstractContainerScreenAccessor acc;
	private static boolean creative;
	private static Slot oldSlot;
	private static double accumulatedScroll;
	private static boolean canLmbDrag, canRmbDrag, rmbLeftOriginalSlot;
	/** Right-drag state: where the press happened, the last mouse position, and the slot the mouse was last over. */
	private static Slot rmbStart, rmbLast;
	private static double lastDX, lastDY;

	private MouseTweaks() {}

	public static void init() {
		ScreenEvents.BEFORE_INIT.register((mc, scr, w, h) -> {
			ScreenMouseEvents.allowMouseClick(scr).register((s, e) -> {
				int b = bt(e.button());
				return b < 0 || !ClearCombatClient.CONFIG.modEnabled || !onClicked(s, e.x(), e.y(), b);
			});
			ScreenMouseEvents.allowMouseDrag(scr).register((s, e, dx, dy) -> {
				int b = bt(e.button());
				return b < 0 || !ClearCombatClient.CONFIG.modEnabled || !onDrag(s, e.x(), e.y(), b);
			});
			ScreenMouseEvents.allowMouseRelease(scr).register((s, e) -> {
				int b = bt(e.button());
				return b < 0 || !ClearCombatClient.CONFIG.modEnabled || !onReleased(s, e.x(), e.y(), b);
			});
			ScreenMouseEvents.afterMouseScroll(scr).register((s, x, y, h2, v, consumed) -> {
				if (consumed || !ClearCombatClient.CONFIG.modEnabled) return false;
				return onScrolled(s, x, y, v);
			});
		});
	}

	/** Returns 0 for left, 1 for right, -1 for anything else. */
	private static int bt(int event) { return event == LEFT ? 0 : event == RIGHT ? 1 : -1; }

	private static void update(Screen s) {
		if (s == openScreen) return;
		openScreen = s;
		screen = null;
		acc = null;
		oldSlot = null;
		accumulatedScroll = 0;
		canLmbDrag = canRmbDrag = rmbLeftOriginalSlot = false;
		rmbStart = rmbLast = null;
		if (s instanceof AbstractContainerScreen<?> a) {
			screen = a;
			acc = (AbstractContainerScreenAccessor) (Object) a;
			creative = s instanceof CreativeModeInventoryScreen;
		}
	}

	// ------------------------------------------------------------ slot helpers

	private static Minecraft mc() { return Minecraft.getInstance(); }

	private static ItemStack carried() { return mc().player.containerMenu.getCarried(); }

	private static boolean isPlayerSlot(Slot s) { return s.container == mc().player.getInventory(); }

	private static boolean ignored(Slot s) {
		return creative && !isPlayerSlot(s); // in creative only the inventory itself is tweaked
	}

	private static boolean isOutput(Slot s) {
		return s instanceof ResultSlot || s instanceof FurnaceResultSlot || s instanceof MerchantResultSlot;
	}

	private static boolean compatible(ItemStack a, ItemStack b) {
		return a.isEmpty() || b.isEmpty() || (ItemStack.isSameItem(a, b) && ItemStack.isSameItemSameComponents(a, b));
	}

	/** button: 0 = left, 1 = right. */
	private static void click(Slot s, int button, boolean shift) {
		acc.clearcombat$slotClicked(s, s.index, button, shift ? ContainerInput.QUICK_MOVE : ContainerInput.PICKUP);
	}

	// ------------------------------------------------------------ mouse events

	private static boolean onClicked(Screen s, double x, double y, int button) {
		update(s);
		if (screen == null || mc().player == null) return false;
		oldSlot = acc.clearcombat$getHoveredSlot(x, y);
		ItemStack held = carried();
		if (button == 0) {
			if (held.isEmpty()) canLmbDrag = true;
		} else {
			if (held.isEmpty() || !ClearCombatClient.CONFIG.mtRmb) return false;
			canRmbDrag = true;
			rmbLeftOriginalSlot = false;
			rmbStart = rmbLast = oldSlot;
			lastDX = x;
			lastDY = y;
		}
		return false;
	}

	private static boolean onReleased(Screen s, double x, double y, int button) {
		update(s);
		if (screen == null) return false;
		if (button == 0) canLmbDrag = false;
		else { canRmbDrag = false; rmbStart = rmbLast = null; }
		return false;
	}

	/** Drops one item from the cursor stack into the slot. */
	private static void rmbPlaceOne(Slot slot) {
		ItemStack held = carried();
		if (slot == null || held.isEmpty() || ignored(slot) || isOutput(slot)) return;
		if (!(held.getItem() instanceof BundleItem)) {
			if (!slot.mayPlace(held)) return;
			if (!compatible(held, slot.getItem())) return;
			if (slot.getItem().getCount() >= slot.getMaxStackSize(slot.getItem())) return;
		}
		click(slot, 1, false);
	}

	/** Every slot the mouse passed over between the last event and this one, in order (a fast drag can skip slots). */
	private static List<Slot> slotsAlongPath(double x, double y) {
		List<Slot> path = new ArrayList<>();
		double dx = x - lastDX, dy = y - lastDY;
		int steps = Math.max(1, (int) Math.ceil(Math.max(Math.abs(dx), Math.abs(dy)) / 2.0));
		for (int i = 1; i <= steps; i++) {
			Slot sl = acc.clearcombat$getHoveredSlot(lastDX + dx * i / steps, lastDY + dy * i / steps);
			if (path.isEmpty() || path.get(path.size() - 1) != sl) path.add(sl); // null = the mouse is between slots
		}
		lastDX = x;
		lastDY = y;
		return path;
	}

	private static boolean onRmbDrag(double x, double y) {
		if (!canRmbDrag || !ClearCombatClient.CONFIG.mtRmb) return false;
		List<Slot> path = slotsAlongPath(x, y);
		Slot now = acc.clearcombat$getHoveredSlot(x, y);
		oldSlot = now;
		if (!rmbLeftOriginalSlot) {
			boolean stillOnStart = path.stream().allMatch(sl -> sl == rmbStart);
			if (stillOnStart) return false; // a plain click on one slot stays vanilla's
			// vanilla's own right-drag split would fight with us: switch it off the first time we leave the start slot
			rmbLeftOriginalSlot = true;
			vanillaRmbOff();
			rmbPlaceOne(rmbStart);
		}
		// one item each time the mouse ENTERS a slot, so going back over a slot adds one more
		for (Slot sl : path) {
			if (sl != rmbLast) rmbPlaceOne(sl);
			rmbLast = sl;
		}
		return false;
	}

	private static boolean onDrag(Screen s, double x, double y, int button) {
		update(s);
		if (screen == null || mc().player == null) return false;
		if (button == 1) return onRmbDrag(x, y);
		Slot now = acc.clearcombat$getHoveredSlot(x, y);
		if (now == oldSlot) return false;
		ItemStack held = carried();
		HudConfig cfg = ClearCombatClient.CONFIG;
		oldSlot = now;
		if (now == null || ignored(now)) return false;

		if (button == 0) {
			if (!canLmbDrag) return false;
			ItemStack here = now.getItem();
			if (here.isEmpty()) return false;
			boolean shift = InputConstants.isKeyDown(InputConstants.KEY_LSHIFT) || InputConstants.isKeyDown(InputConstants.KEY_RSHIFT);
			if (held.isEmpty()) {
				if (!cfg.mtLmbNoItem || !shift) return false;
				click(now, 0, true);
			} else {
				if (!cfg.mtLmbItem) return false;
				if (!compatible(held, here)) return false;
				if (shift) {
					click(now, 0, true);
				} else {
					if (held.getCount() + here.getCount() > held.getMaxStackSize()) return false;
					click(now, 0, false);
					if (!isOutput(now)) click(now, 0, false);
				}
			}
		}
		return false;
	}

	/** Cancels vanilla's right-button drag split so only our one-per-slot placement happens. */
	private static void vanillaRmbOff() {
		acc.clearcombat$setSkipNextRelease(true);
		if (acc.clearcombat$getIsQuickCrafting() && acc.clearcombat$getQuickCraftingButton() == RIGHT) {
			acc.clearcombat$setIsQuickCrafting(false);
		}
	}

	// ------------------------------------------------------------ mouse wheel

	private static boolean onScrolled(Screen s, double x, double y, double amount) {
		update(s);
		HudConfig cfg = ClearCombatClient.CONFIG;
		if (screen == null || mc().player == null || !cfg.mtWheel) return false;
		Slot sel = acc.clearcombat$getHoveredSlot(x, y);
		if (sel == null || ignored(sel)) return false;
		ItemStack selStack = sel.getItem();

		double scaled = cfg.mtScrollProportional ? amount : Math.signum(amount);
		if (accumulatedScroll != 0 && Math.signum(scaled) != Math.signum(accumulatedScroll)) accumulatedScroll = 0;
		accumulatedScroll += scaled;
		int whole = (int) accumulatedScroll;
		accumulatedScroll -= whole;
		if (whole == 0) return true;

		List<Slot> slots = screen.getMenu().slots;
		int times = Math.abs(whole);
		boolean pushItems = whole < 0; // scrolling down pushes items out of the slot, up pulls them in
		if (cfg.mtPositionAware && otherInventoryIsAbove(sel, slots)) pushItems = !pushItems;
		if (cfg.mtInvertScroll) pushItems = !pushItems;

		ItemStack held = carried();
		if (isOutput(sel)) {
			// crafting results: scroll up crafts one more, scroll down moves what is crafted over
			if (!compatible(held, selStack)) return true;
			if (held.isEmpty()) {
				if (!pushItems) return true;
				while (times-- > 0) {
					List<Slot> targets = pushSlots(slots, sel, selStack.getCount());
					if (targets == null) break;
					click(sel, 0, false);
					for (int i = 0; i < targets.size(); i++) {
						Slot t = targets.get(i);
						if (i == targets.size() - 1) click(t, 0, false);
						else {
							int room = t.getMaxStackSize(t.getItem()) - t.getItem().getCount();
							while (room-- > 0) click(t, 1, false);
						}
					}
				}
			} else {
				while (times-- > 0) click(sel, 0, false);
			}
			return true;
		}

		if (!held.isEmpty() && compatible(held, selStack)) return true; // don't fight a stack that's being carried
		if (pushItems) {
			if (!selStack.isEmpty() && !sel.mayPlace(selStack)) return true;
			times = Math.min(times, selStack.getCount());
			List<Slot> targets = pushSlots(slots, sel, times);
			if (targets == null || targets.isEmpty()) return true;
			boolean wasHolding = !held.isEmpty();
			// pick the stack (or enough of it) up, spread it into the targets, then put the rest back
			boolean takeAll = held.isEmpty() && selStack.getCount() <= times;
			click(sel, takeAll ? 0 : 1, false);
			times = Math.min(times, carried().getCount());
			for (Slot t : targets) {
				int room = Math.min(t.getMaxStackSize(t.getItem()) - t.getItem().getCount(), times);
				times -= room;
				while (room-- > 0) click(t, 1, false);
			}
			boolean holdingNow = !carried().isEmpty();
			if (wasHolding || holdingNow) click(sel, 0, false);
		} else {
			// pull items into the hovered slot from the other inventory
			int space = (selStack.isEmpty() ? sel.getMaxStackSize() : sel.getMaxStackSize(selStack)) - selStack.getCount();
			times = Math.min(times, space);
			while (times > 0) {
				Slot from = pullSlot(slots, sel);
				if (from == null) break;
				ItemStack fs = from.getItem();
				int fromCount = fs.getCount();
				if (isOutput(from)) {
					if (space < fromCount) break;
					space -= fromCount;
					times = Math.min(times - 1, space);
					if (!selStack.isEmpty() && !sel.mayPlace(selStack)) break;
					click(from, 0, false);
					click(sel, 0, false);
					click(from, 0, false);
					continue;
				}
				boolean selHasItem = !selStack.isEmpty();
				if (selHasItem && !sel.mayPlace(selStack)) break;
				click(from, 0, false);
				int carriedCount = carried().getCount();
				int n = Math.min(carriedCount, times);
				if (n == carriedCount) click(sel, 0, false);
				else for (int i = 0; i < n; i++) click(sel, 1, false);
				space -= n;
				times -= n;
				if (!carried().isEmpty()) click(from, 0, false); // put the leftover back
			}
		}
		return true;
	}

	private static boolean otherInventoryIsAbove(Slot sel, List<Slot> slots) {
		boolean selPlayer = isPlayerSlot(sel);
		int above = 0, below = 0;
		for (Slot o : slots) {
			if (isPlayerSlot(o) == selPlayer) continue;
			if (o.y < sel.y) above++; else below++;
		}
		return above > below;
	}

	/** The next slot in the other inventory with a stack that can be pulled into {@code target}. */
	private static Slot pullSlot(List<Slot> slots, Slot target) {
		boolean lastToFirst = ClearCombatClient.CONFIG.mtLastToFirst;
		boolean targetIsContainer = !isPlayerSlot(target);
		ItemStack want = target.getItem();
		for (int k = 0; k < slots.size(); k++) {
			Slot s = slots.get(lastToFirst ? slots.size() - 1 - k : k);
			if (ignored(s)) continue;
			if (!isPlayerSlot(s) == targetIsContainer) continue; // must be the other side
			ItemStack st = s.getItem();
			if (st.isEmpty() || !compatible(want, st)) continue;
			return s;
		}
		return null;
	}

	/**
	 * Slots in the other inventory that can take items from {@code source}: first partly filled matching stacks,
	 * then empty slots. Null when nothing can take any.
	 */
	private static List<Slot> pushSlots(List<Slot> slots, Slot source, int amount) {
		ItemStack st = source.getItem();
		boolean sourceIsContainer = !isPlayerSlot(source);
		List<Slot> partial = new ArrayList<>(), empty = new ArrayList<>();
		for (Slot s : slots) {
			if (s == source || ignored(s) || isOutput(s)) continue;
			if (!isPlayerSlot(s) == sourceIsContainer) continue; // must be the other side
			ItemStack o = s.getItem();
			if (!s.mayPlace(st)) continue;
			if (o.isEmpty()) empty.add(s);
			else if (compatible(st, o) && o.getCount() < s.getMaxStackSize(o)) partial.add(s);
		}
		boolean last = ClearCombatClient.CONFIG.mtLastToFirst;
		if (last) { java.util.Collections.reverse(partial); java.util.Collections.reverse(empty); }
		List<Slot> out = new ArrayList<>();
		int room = 0;
		for (Slot s : partial) { out.add(s); room += s.getMaxStackSize(s.getItem()) - s.getItem().getCount(); if (room >= amount) return out; }
		for (Slot s : empty) { out.add(s); room += s.getMaxStackSize(st); if (room >= amount) return out; }
		return out.isEmpty() ? null : out;
	}
}
