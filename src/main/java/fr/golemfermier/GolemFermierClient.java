package fr.golemfermier;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

public class GolemFermierClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		EntityRendererRegistry.register(GolemFermier.FARMER_GOLEM, FarmerGolemRenderer::new);
	}
}
