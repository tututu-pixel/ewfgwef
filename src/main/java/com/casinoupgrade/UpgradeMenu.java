package com.casinoupgrade;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public class UpgradeMenu extends AbstractContainerMenu {
	public static final int SPIN_TICKS = 80;
	public static final int SPIN_BUTTON = 0;
	public static final int NONE = 0, WIN = 1, LOSE = 2;

	private static final int TICKS_LEFT = 0, CHANCE = 1, ROLL = 2, RESULT = 3;

	private final Container input = new SimpleContainer(2);
	private final ContainerData data = new SimpleContainerData(4);
	private final ContainerLevelAccess access;
	private final Player player;
	private long spinEnd;
	private long resultEnd;

	public UpgradeMenu(int syncId, Inventory inventory) {
		this(syncId, inventory, ContainerLevelAccess.NULL);
	}

	public UpgradeMenu(int syncId, Inventory inventory, ContainerLevelAccess access) {
		super(CasinoUpgrade.MENU, syncId);
		this.access = access;
		this.player = inventory.player;

		// 0 — предмет на кону
		addSlot(new Slot(input, 0, 20, 38) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return !isSpinning() && Upgrades.find(stack) != null;
			}

			@Override
			public boolean mayPickup(Player p) {
				return !isSpinning();
			}

			@Override
			public int getMaxStackSize() {
				return 1;
			}
		});
		// 1 — фишки (ставка)
		addSlot(new Slot(input, 1, 20, 74) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return !isSpinning() && Upgrades.chipBonus(stack) > 0;
			}

			@Override
			public boolean mayPickup(Player p) {
				return !isSpinning();
			}
		});

		addStandardInventorySlots(inventory, 8, 140);
		addDataSlots(data);
	}

	public boolean isSpinning() {
		return data.get(TICKS_LEFT) > 0;
	}

	public int ticksLeft() {
		return data.get(TICKS_LEFT);
	}

	public int roll() {
		return data.get(ROLL);
	}

	public int result() {
		return data.get(RESULT);
	}

	/** Во время прокрутки — зафиксированный шанс, иначе предварительный. */
	public int shownChance() {
		// пока крутится и пока показан итог, зелёная зона соответствует этой прокрутке
		if (isSpinning() || data.get(RESULT) != NONE) return data.get(CHANCE);
		Upgrades.Upgrade upgrade = Upgrades.find(input.getItem(0));
		if (upgrade == null) return 0;
		return Upgrades.chance(upgrade.baseChance(), input.getItem(1));
	}

	@Override
	public boolean clickMenuButton(Player clicker, int buttonId) {
		if (buttonId != SPIN_BUTTON || isSpinning()) return false;
		Upgrades.Upgrade upgrade = Upgrades.find(input.getItem(0));
		if (upgrade == null) return false;

		ItemStack chips = input.getItem(1);
		int chance = Upgrades.chance(upgrade.baseChance(), chips);
		chips.shrink(Upgrades.chipsUsed(upgrade.baseChance(), chips));

		data.set(CHANCE, chance);
		data.set(ROLL, clicker.getRandom().nextInt(100)); // решает только сервер
		data.set(RESULT, NONE);
		data.set(TICKS_LEFT, SPIN_TICKS);
		spinEnd = clicker.level().getGameTime() + SPIN_TICKS;
		broadcastChanges();
		return true;
	}

	/** Вызывается сервером каждый тик, пока меню открыто. */
	@Override
	public void broadcastChanges() {
		if (!player.level().isClientSide() && isSpinning()) {
			int left = (int) Math.max(0, spinEnd - player.level().getGameTime());
			if (left == 0) {
				finish();
			} else {
				data.set(TICKS_LEFT, left);
			}
		} else if (!player.level().isClientSide() && result() != NONE
				&& player.level().getGameTime() >= resultEnd) {
			data.set(RESULT, NONE);
		}
		super.broadcastChanges();
	}

	private void finish() {
		data.set(TICKS_LEFT, 0);
		ItemStack stake = input.getItem(0);
		Upgrades.Upgrade upgrade = Upgrades.find(stake);
		if (upgrade == null) return;

		boolean won = data.get(ROLL) < data.get(CHANCE);
		// transmuteCopy сохраняет чары, имя и износ
		input.setItem(0, won ? stake.transmuteCopy(upgrade.result()) : ItemStack.EMPTY);
		data.set(RESULT, won ? WIN : LOSE);
		resultEnd = player.level().getGameTime() + 60;

		player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
				won ? SoundEvents.PLAYER_LEVELUP : SoundEvents.ANVIL_LAND,
				SoundSource.PLAYERS, 1.0F, 1.0F);
	}

	@Override
	public ItemStack quickMoveStack(Player p, int index) {
		Slot slot = slots.get(index);
		if (isSpinning() || !slot.hasItem()) return ItemStack.EMPTY;
		ItemStack stack = slot.getItem();
		ItemStack original = stack.copy();

		if (index < 2) {
			if (!moveItemStackTo(stack, 2, slots.size(), true)) return ItemStack.EMPTY;
		} else {
			boolean moved = false;
			// алмаз и золото могут быть и фишкой, и ставкой: сначала в фишки
			if (Upgrades.chipBonus(stack) > 0) moved = moveItemStackTo(stack, 1, 2, false);
			if (!moved && Upgrades.find(stack) != null) moved = moveItemStackTo(stack, 0, 1, false);
			if (!moved) return ItemStack.EMPTY;
		}

		if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
		else slot.setChanged();
		return original;
	}

	@Override
	public boolean stillValid(Player p) {
		return stillValid(access, p, CasinoUpgrade.TABLE);
	}

	@Override
	public void removed(Player p) {
		// Закрыли окно во время прокрутки — результат всё равно засчитывается
		if (!p.level().isClientSide() && isSpinning()) finish();
		super.removed(p);
		access.execute((level, pos) -> clearContainer(p, input));
	}
}
