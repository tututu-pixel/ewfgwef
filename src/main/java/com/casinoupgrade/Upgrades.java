package com.casinoupgrade;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Все правила казино: что во что улучшается и с каким шансом. Меняйте числа здесь. */
public final class Upgrades {
	private record Chain(List<String> items, int[] chances) { }

	public record Upgrade(Item result, int baseChance) { }

	/** Бонус к шансу (в процентах) за ОДИН предмет ставки. */
	private static final Map<String, Integer> CHIPS = Map.of(
			"gold_ingot", 2,
			"emerald", 3,
			"diamond", 7,
			"netherite_ingot", 25);

	public static final int MAX_CHANCE = 90;

	private static final List<Chain> CHAINS = new ArrayList<>();

	static {
		// Инструменты и оружие: дерево -> камень -> медь -> железо -> алмаз -> незерит
		for (String type : List.of("sword", "pickaxe", "axe", "shovel", "hoe", "spear")) {
			chain(new int[] {70, 60, 50, 35, 20},
					"wooden_" + type, "stone_" + type, "copper_" + type,
					"iron_" + type, "diamond_" + type, "netherite_" + type);
		}
		// Броня: кожа -> медь -> железо -> алмаз -> незерит
		for (String type : List.of("helmet", "chestplate", "leggings", "boots")) {
			chain(new int[] {60, 50, 35, 20},
					"leather_" + type, "copper_" + type, "iron_" + type,
					"diamond_" + type, "netherite_" + type);
		}
		// Ресурсы
		chain(new int[] {55, 45, 30, 15, 8},
				"coal", "copper_ingot", "iron_ingot", "gold_ingot", "diamond", "netherite_scrap");
		// Яблоки
		chain(new int[] {30, 5}, "apple", "golden_apple", "enchanted_golden_apple");
	}

	private static void chain(int[] chances, String... items) {
		CHAINS.add(new Chain(List.of(items), chances));
	}

	private static String vanillaName(ItemStack stack) {
		Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
		return id.getNamespace().equals("minecraft") ? id.getPath() : "";
	}

	/** null, если предмет улучшить нельзя. */
	public static Upgrade find(ItemStack stack) {
		if (stack.isEmpty()) return null;
		String name = vanillaName(stack);
		for (Chain chain : CHAINS) {
			int i = chain.items().indexOf(name);
			if (i < 0 || i >= chain.items().size() - 1) continue;
			Item next = BuiltInRegistries.ITEM
					.getOptional(Identifier.withDefaultNamespace(chain.items().get(i + 1)))
					.orElse(null);
			return next == null ? null : new Upgrade(next, chain.chances()[i]);
		}
		return null;
	}

	public static int chipBonus(ItemStack stack) {
		return stack.isEmpty() ? 0 : CHIPS.getOrDefault(vanillaName(stack), 0);
	}

	/** Сколько фишек реально нужно: лишние не сгорают. */
	public static int chipsUsed(int baseChance, ItemStack chips) {
		int bonus = chipBonus(chips);
		if (bonus == 0) return 0;
		int needed = (Math.max(0, MAX_CHANCE - baseChance) + bonus - 1) / bonus;
		return Math.min(chips.getCount(), needed);
	}

	public static int chance(int baseChance, ItemStack chips) {
		return Math.min(MAX_CHANCE, baseChance + chipsUsed(baseChance, chips) * chipBonus(chips));
	}
}
