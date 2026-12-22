package com.casinoupgrade;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;

public class CasinoUpgrade implements ModInitializer {
	public static final String ID = "casinoupgrade";

	public static Block TABLE;
	public static MenuType<UpgradeMenu> MENU;

	@Override
	public void onInitialize() {
		Identifier id = Identifier.fromNamespaceAndPath(ID, "upgrade_table");
		ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, id);
		ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, id);

		TABLE = Registry.register(BuiltInRegistries.BLOCK, blockKey, new UpgradeTableBlock(
				BlockBehaviour.Properties.of().strength(2.5F).sound(SoundType.WOOD).setId(blockKey)));
		Registry.register(BuiltInRegistries.ITEM, itemKey,
				new BlockItem(TABLE, new Item.Properties().useBlockDescriptionPrefix().setId(itemKey)));

		MENU = Registry.register(BuiltInRegistries.MENU, id,
				new MenuType<>(UpgradeMenu::new, FeatureFlagSet.of()));

		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS)
				.register(tab -> tab.accept(TABLE.asItem()));
	}
}
