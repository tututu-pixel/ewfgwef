package com.casinoupgrade.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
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

	public UpgradeScreen(UpgradeMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, 176, 222);
		this.inventoryLabelY = 129;
	}

	@Override
	protected void init() {
		super.init();
		spinButton = addRenderableWidget(Button.builder(Component.translatable("casinoupgrade.spin"),
						button -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, UpgradeMenu.SPIN_BUTTON))
				.bounds(leftPos + 48, topPos + 110, 100, 18)
				.build());
		updateButton();
	}

	private void updateButton() {
		spinButton.active = !menu.isSpinning() && Upgrades.find(menu.getSlot(0).getItem()) != null;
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
		graphics.centeredText(font, title, imageWidth / 2, 7, GOLD);
		graphics.text(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, GRAY, false);
		graphics.centeredText(font, Component.translatable("casinoupgrade.item"), 28, 27, GRAY);
		graphics.centeredText(font, Component.translatable("casinoupgrade.chips"), 28, 63, GRAY);

		int chance = menu.shownChance();
		graphics.centeredText(font, chance > 0 ? chance + "%" : "?", WHEEL_X, WHEEL_Y - 4, WHITE);

		if (!menu.isSpinning() && menu.result() == UpgradeMenu.WIN) {
			graphics.centeredText(font, Component.translatable("casinoupgrade.win"), WHEEL_X, WHEEL_Y + 8, GREEN);
		} else if (!menu.isSpinning() && menu.result() == UpgradeMenu.LOSE) {
			graphics.centeredText(font, Component.translatable("casinoupgrade.lose"), WHEEL_X, WHEEL_Y + 8, 0xFFFF5555);
		}

		// Что получится при выигрыше
		Upgrades.Upgrade upgrade = Upgrades.find(menu.getSlot(0).getItem());
		if (upgrade != null) {
			graphics.centeredText(font, Component.translatable("casinoupgrade.prize"), 154, 45, GRAY);
			graphics.item(new ItemStack(upgrade.result()), 146, 57);
		}
	}
}
