package com.yan.herobrian.client;

import com.yan.herobrian.client.settings.SettingsUI;
import com.yan.herobrian.registry.ModEntities;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

public class HerobrianModClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		EntityRendererRegistry.register(ModEntities.HEROBRIAN, HerobrianRenderer::new);
		SettingsUI.register();
	}
}