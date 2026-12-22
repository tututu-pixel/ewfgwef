package com.casinoupgrade;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Цены предметов и расчёт шанса. Меняйте числа здесь. */
public final class Upgrades {
	public static final int MAX_CHANCE = 90;
	/** 95 означает, что казино забирает в среднем 5%. */
	private static final int PAYBACK = 95;

	private static final Map<String, Integer> PRICES = new HashMap<>();
	private static final Set<String> BANNED = Set.of(
			"air", "barrier", "bedrock", "command_block", "chain_command_block", "repeating_command_block",
			"command_block_minecart", "structure_block", "structure_void", "jigsaw", "light", "debug_stick",
			"knowledge_book", "end_portal_frame", "spawner", "trial_spawner", "vault", "reinforced_deepslate",
			"budding_amethyst", "petrified_oak_slab", "test_block", "test_instance_block");

	private static void price(int value, String... names) {
		for (String name : names) PRICES.put(name, value);
	}

	static {
		price(1, "dirt", "cobblestone", "stone", "netherrack", "sand", "gravel", "stick");
		price(6, "string", "bone", "flint", "feather");
		price(8, "coal", "charcoal", "redstone", "quartz", "amethyst_shard");
		price(10, "copper_ingot", "raw_copper", "lapis_lazuli");
		price(12, "leather", "glowstone_dust", "iron_bars");
		price(16, "gunpowder", "shield", "bow");
		price(24, "slime_ball");
		price(32, "iron_ingot", "raw_iron", "obsidian", "crying_obsidian");
		price(48, "gold_ingot", "raw_gold", "golden_carrot");
		price(64, "emerald", "ender_pearl", "shears", "experience_bottle");
		price(96, "blaze_rod", "breeze_rod", "bucket", "water_bucket", "lava_bucket", "crossbow", "tnt");
		price(128, "ghast_tear", "compass", "ender_eye");
		price(180, "hopper", "minecart", "clock", "blast_furnace", "cauldron", "piston", "sticky_piston");
		price(200, "saddle", "name_tag", "sponge", "wet_sponge", "dragon_breath", "nautilus_shell");
		price(256, "diamond", "jukebox");
		price(300, "echo_shard");
		price(400, "golden_apple", "end_crystal");
		price(500, "enchanted_book", "ender_chest", "zombie_head", "skeleton_skull", "creeper_head", "piglin_head");
		price(512, "netherite_scrap", "ancient_debris");
		price(600, "shulker_shell", "enchanting_table");
		price(1000, "anvil", "chipped_anvil", "damaged_anvil");
		price(1500, "wither_skeleton_skull");
		price(2000, "totem_of_undying", "heart_of_the_sea", "netherite_upgrade_smithing_template");
		price(2240, "netherite_ingot");
		price(2600, "recovery_compass", "lodestone");
		price(3000, "trident", "conduit", "dragon_head");
		price(5000, "mace", "heavy_core");
		price(6000, "enchanted_golden_apple");
		price(8000, "nether_star");
		price(8200, "beacon");
		price(12000, "elytra");
		price(40000, "dragon_egg");
	}

	/** Цена одной штуки. 0 — предмет нельзя ни ставить, ни получить. */
	public static int price(Item item) {
		String name = BuiltInRegistries.ITEM.getKey(item).getPath();
		if (BANNED.contains(name) || name.endsWith("_spawn_egg") || name.equals("player_head")) return 0;

		Integer exact = PRICES.get(name);
		if (exact != null) return exact;

		int gear = gearPrice(name);
		if (gear > 0) return gear;

		// Блоки из девяти слитков, самородки, руды
		if (name.endsWith("_block")) {
			String base = name.substring(0, name.length() - 6);
			for (String key : new String[] {base, base + "_ingot"}) {
				if (PRICES.containsKey(key)) return PRICES.get(key) * 9;
			}
		}
		if (name.endsWith("_nugget")) return Math.max(1, PRICES.getOrDefault(name.replace("_nugget", "_ingot"), 9) / 9);
		if (name.endsWith("_ore")) {
			if (name.contains("diamond")) return 384;
			if (name.contains("emerald")) return 96;
			if (name.contains("gold")) return 64;
			if (name.contains("iron")) return 48;
			return 16;
		}
		if (name.endsWith("shulker_box")) return 1300;
		if (name.endsWith("_smithing_template")) return 800;
		if (name.startsWith("music_disc_")) return 400;
		if (name.endsWith("_log") || name.endsWith("_wood") || name.endsWith("_wool")) return 4;

		// Всё остальное оценивается по материалу в названии и по редкости
		if (name.contains("netherite")) return 2500;
		if (name.contains("diamond")) return 512;
		if (name.contains("emerald")) return 128;
		if (name.contains("gold")) return 96;
		if (name.contains("iron") || name.contains("rail")) return 48;
		if (name.contains("copper")) return 30;
		return switch (new ItemStack(item).getRarity()) {
			case UNCOMMON -> 200;
			case RARE -> 1000;
			case EPIC -> 5000;
			default -> 4;
		};
	}

	private static int gearPrice(String name) {
		int split = name.indexOf('_');
		if (split < 0) return 0;
		int material = switch (name.substring(0, split)) {
			case "wooden" -> 1;
			case "stone" -> 2;
			case "leather" -> 12;
			case "copper" -> 10;
			case "chainmail" -> 24;
			case "iron" -> 32;
			case "golden" -> 48;
			case "diamond", "netherite" -> 256;
			default -> 0;
		};
		int parts = switch (name.substring(split + 1)) {
			case "shovel", "spear" -> 1;
			case "sword", "hoe" -> 2;
			case "pickaxe", "axe" -> 3;
			case "boots" -> 4;
			case "helmet" -> 5;
			case "horse_armor", "nautilus_armor" -> 6;
			case "leggings" -> 7;
			case "chestplate" -> 8;
			default -> 0;
		};
		if (material == 0 || parts == 0) return 0;
		return material * parts + (name.startsWith("netherite_") ? 2240 : 0);
	}

	/** Цена всей стопки; изношенные вещи стоят дешевле. */
	public static long betValue(ItemStack stack) {
		if (stack.isEmpty()) return 0;
		long value = (long) price(stack.getItem()) * stack.getCount();
		if (value > 0 && stack.isDamageableItem()) {
			value = Math.max(1, value * (stack.getMaxDamage() - stack.getDamageValue()) / stack.getMaxDamage());
		}
		return value;
	}

	/** Шанс в процентах. 0 — крутить нельзя. */
	public static int chance(ItemStack bet, Item target) {
		int targetPrice = price(target);
		if (targetPrice <= 0) return 0;
		return (int) Math.min(MAX_CHANCE, betValue(bet) * PAYBACK / targetPrice);
	}
}
