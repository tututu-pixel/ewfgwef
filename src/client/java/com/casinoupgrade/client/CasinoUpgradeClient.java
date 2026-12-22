package com.casinoupgrade.client;

import net.minecraft.client.gui.screens.MenuScreens;

import net.fabricmc.api.ClientModInitializer;

import com.casinoupgrade.CasinoUpgrade;

public class CasinoUpgradeClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		MenuScreens.register(CasinoUpgrade.MENU, UpgradeScreen::new);
	}
}
