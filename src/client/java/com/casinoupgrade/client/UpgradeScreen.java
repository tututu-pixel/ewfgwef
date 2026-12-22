package com.casinoupgrade.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import com.casinoupgrade.UpgradeMenu;
import com.casinoupgrade.Upgrades;

/** Всё рисуется прямоугольниками, поэтому текстуры интерфейса не нужны. */
public class UpgradeScreen extends AbstractContainerScreen<UpgradeMenu> {
	private static final int WHEEL_X = 98, WHEEL_Y = 66, RADIUS = 40;
	private static final int GOLD = 0xFFFFC83D, WHITE = 0xFFFFFFFF, GRAY = 0xFFAAAAAA;
	private static final int GREEN = 0xFF35C759, RED = 0xFF8E2430;

	private Button spinButton;
	private int lastSegment = -1;

	private static final int COLUMNS = 6, ROWS = 10, GRID_X = 181, GRID_Y = 24, CELL = 18;
	private final List<Item> found = new ArrayList<>();
	private EditBox search;
	private int scroll;

	public UpgradeScreen(UpgradeMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, 294, 222);
		this.inventoryLabelY = 129;
	}

	@Override
	protected void init() {
		super.init();
		spinButton = addRenderableWidget(Button.builder(Component.translatable("casinoupgrade.spin"),
						button -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, UpgradeMenu.SPIN_BUTTON))
				.bounds(leftPos + 48, topPos + 110, 100, 18)
				.build());
		String query = search == null ? "" : search.getValue();
		search = new EditBox(font, leftPos + 181, topPos + 6, 106, 14, Component.translatable("casinoupgrade.search"));
		search.setMaxLength(50);
		search.setHint(Component.translatable("casinoupgrade.search"));
		search.setValue(query);
		search.setResponder(text -> {
			scroll = 0;
			filter(text);
		});
		addRenderableWidget(search);
		filter(query);
		updateButton();
	}

	/** Поиск по названию на языке игры или по id (например, diamond). */
	private void filter(String text) {
		String query = text.trim().toLowerCase(Locale.ROOT);
		found.clear();
		for (Item item : BuiltInRegistries.ITEM) {
			if (Upgrades.price(item) <= 0) continue;
			String name = new ItemStack(item).getHoverName().getString().toLowerCase(Locale.ROOT);
			if (name.contains(query) || BuiltInRegistries.ITEM.getKey(item).getPath().contains(query)) {
				found.add(item);
			}
		}
	}

	private int maxScroll() {
		return Math.max(0, (found.size() + COLUMNS - 1) / COLUMNS - ROWS);
	}

	/** Предмет списка под курсором или null. */
	private Item itemAt(double mouseX, double mouseY) {
		double dx = mouseX - leftPos - GRID_X, dy = mouseY - topPos - GRID_Y;
		if (dx < 0 || dy < 0 || dx >= COLUMNS * CELL || dy >= ROWS * CELL) return null;
		int index = (scroll + (int) (dy / CELL)) * COLUMNS + (int) (dx / CELL);
		return index < found.size() ? found.get(index) : null;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		Item item = itemAt(event.x(), event.y());
		if (item != null) {
			if (!menu.isSpinning()) {
				minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 1 + BuiltInRegistries.ITEM.getId(item));
			}
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		if (x >= leftPos + 176 && x < leftPos + imageWidth) {
			scroll = Math.max(0, Math.min(maxScroll(), scroll - (int) Math.signum(scrollY) * 2));
			return true;
		}
		return super.mouseScrolled(x, y, scrollX, scrollY);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		// пока печатаем в поиске, клавиша инвентаря (E) не должна закрывать окно
		if (search.isFocused() && !event.isEscape()) {
			search.keyPressed(event);
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(graphics, mouseX, mouseY, partialTick);
		Item item = itemAt(mouseX, mouseY);
		if (item != null) graphics.setTooltipForNextFrame(font, new ItemStack(item), mouseX, mouseY);
	}

	private void updateButton() {
		spinButton.active = !menu.isSpinning() && menu.target() != null
				&& Upgrades.chance(menu.getSlot(0).getItem(), menu.target()) > 0;
	}

	@Override
	protected void containerTick() {
		super.containerTick();
		updateButton();
		if (menu.isSpinning()) {
			int segment = pointer(menu.ticksLeft());
			if (segment != lastSegment) {
				Minecraft.getInstance().getSoundManager()
						.play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.6F));
			}
			lastSegment = segment;
		}
	}

	/** Позиция стрелки 0..99: три круга с замедлением и остановка на выпавшем числе. */
	private int pointer(float ticksLeft) {
		float t = Math.min(1.0F, Math.max(0.0F, 1.0F - ticksLeft / UpgradeMenu.SPIN_TICKS));
		float eased = 1.0F - (1.0F - t) * (1.0F - t) * (1.0F - t);
		return Math.round((300 + menu.roll()) * eased) % 100;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(graphics, mouseX, mouseY, partialTick);
		int x = leftPos, y = topPos;

		graphics.fill(x - 2, y - 2, x + imageWidth + 2, y + imageHeight + 2, GOLD);
		graphics.fill(x, y, x + imageWidth, y + imageHeight, 0xFF1B1030);

		for (Slot slot : menu.slots) {
			graphics.fill(x + slot.x - 1, y + slot.y - 1, x + slot.x + 17, y + slot.y + 17, 0xFF6B5A8E);
			graphics.fill(x + slot.x, y + slot.y, x + slot.x + 16, y + slot.y + 16, 0xFF3A2D57);
		}

		for (int row = 0; row < ROWS; row++) {
			for (int column = 0; column < COLUMNS; column++) {
				int cellX = x + GRID_X + column * CELL, cellY = y + GRID_Y + row * CELL;
				int index = (scroll + row) * COLUMNS + column;
				Item item = index < found.size() ? found.get(index) : null;
				int color = item != null && item == menu.target() ? GOLD : 0xFF3A2D57;
				graphics.fill(cellX, cellY, cellX + CELL - 1, cellY + CELL - 1, color);
				if (item != null) graphics.item(new ItemStack(item), cellX + 1, cellY + 1);
			}
		}

		drawWheel(graphics, x + WHEEL_X, y + WHEEL_Y, partialTick);
	}

	/** 100 делений = 100 процентов, зелёные — выигрышные. */
	private void drawWheel(GuiGraphicsExtractor graphics, int cx, int cy, float partialTick) {
		int chance = menu.shownChance();
		int pointer = -1;
		if (menu.isSpinning()) pointer = pointer(menu.ticksLeft() - partialTick);
		else if (menu.result() != UpgradeMenu.NONE) pointer = menu.roll();

		for (int i = 0; i < 100; i++) {
			double angle = Math.PI * 2 * (i + 0.5) / 100 - Math.PI / 2;
			int px = cx + (int) Math.round(Math.cos(angle) * RADIUS);
			int py = cy + (int) Math.round(Math.sin(angle) * RADIUS);
			graphics.fill(px - 2, py - 2, px + 2, py + 2, i < chance ? GREEN : RED);
		}
		if (pointer >= 0) {
			double angle = Math.PI * 2 * (pointer + 0.5) / 100 - Math.PI / 2;
			for (int r = RADIUS - 12; r <= RADIUS + 6; r += 2) {
				int px = cx + (int) Math.round(Math.cos(angle) * r);
				int py = cy + (int) Math.round(Math.sin(angle) * r);
				graphics.fill(px - 1, py - 1, px + 2, py + 2, WHITE);
			}
		}
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		graphics.centeredText(font, title, 88, 7, GOLD);
		graphics.text(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, GRAY, false);
		graphics.centeredText(font, Component.translatable("casinoupgrade.item"), 28, 47, GRAY);
		graphics.centeredText(font, Component.translatable("casinoupgrade.prize"), 154, 47, GRAY);

		int chance = menu.shownChance();
		graphics.centeredText(font, chance > 0 ? chance + "%" : "?", WHEEL_X, WHEEL_Y - 4, WHITE);

		if (!menu.isSpinning() && menu.result() == UpgradeMenu.WIN) {
			graphics.centeredText(font, Component.translatable("casinoupgrade.win"), WHEEL_X, WHEEL_Y + 8, GREEN);
		} else if (!menu.isSpinning() && menu.result() == UpgradeMenu.LOSE) {
			graphics.centeredText(font, Component.translatable("casinoupgrade.lose"), WHEEL_X, WHEEL_Y + 8, 0xFFFF5555);
		}

		Item target = menu.target();
		if (target == null) {
			graphics.centeredText(font, Component.translatable("casinoupgrade.choose"), 88, 17, GRAY);
		} else {
			graphics.item(new ItemStack(target), 146, 58);
			if (chance == 0 && !menu.getSlot(0).getItem().isEmpty()) {
				graphics.centeredText(font, Component.translatable("casinoupgrade.too_cheap"), 88, 17, 0xFFFF5555);
			}
		}
	}
}
