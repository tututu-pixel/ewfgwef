package com.casinoupgrade;

import net.minecraft.core.registries.BuiltInRegistries;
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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public class UpgradeMenu extends AbstractContainerMenu {
	public static final int SPIN_TICKS = 80;
	/** Кнопка 0 — крутить; кнопка 1 + id предмета — выбрать приз. */
	public static final int SPIN_BUTTON = 0;
	public static final int NONE = 0, WIN = 1, LOSE = 2;

	private static final int TICKS_LEFT = 0, CHANCE = 1, ROLL = 2, RESULT = 3, TARGET = 4;

	private final Container input = new SimpleContainer(1);
	private final ContainerData data = new SimpleContainerData(5);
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

		// ставка: любой предмет, вся стопка
		addSlot(new Slot(input, 0, 20, 58) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return !isSpinning() && Upgrades.betValue(stack) > 0;
			}

			@Override
			public boolean mayPickup(Player p) {
				return !isSpinning();
			}
		});

		addStandardInventorySlots(inventory, 8, 140);
		addDataSlots(data);
	}

	/** Выбранный приз или null. */
	public Item target() {
		int id = data.get(TARGET);
		return id <= 0 ? null : BuiltInRegistries.ITEM.byId(id);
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
		if (isSpinning() || data.get(RESULT) != NONE) return data.get(CHANCE);
		Item target = target();
		return target == null ? 0 : Upgrades.chance(input.getItem(0), target);
	}

	@Override
	public boolean clickMenuButton(Player clicker, int buttonId) {
		if (isSpinning()) return false;

		if (buttonId != SPIN_BUTTON) {
			Item chosen = BuiltInRegistries.ITEM.byId(buttonId - 1);
			if (Upgrades.price(chosen) <= 0) return false;
			data.set(TARGET, buttonId - 1);
			data.set(RESULT, NONE);
			broadcastChanges();
			return true;
		}

		Item target = target();
		if (target == null) return false;
		int chance = Upgrades.chance(input.getItem(0), target);
		if (chance <= 0) return false;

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
		Item target = target();
		if (input.getItem(0).isEmpty() || target == null) return;

		boolean won = data.get(ROLL) < data.get(CHANCE);
		input.setItem(0, won ? new ItemStack(target) : ItemStack.EMPTY);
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

		if (index == 0) {
			if (!moveItemStackTo(stack, 1, slots.size(), true)) return ItemStack.EMPTY;
		} else if (Upgrades.betValue(stack) <= 0 || !moveItemStackTo(stack, 0, 1, false)) {
			return ItemStack.EMPTY;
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
