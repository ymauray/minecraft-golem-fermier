package fr.golemfermier;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

/** Point d'entrée côté client : déclare comment afficher le golem fermier. */
public class GolemFermierClient implements ClientModInitializer {
	/** Le golem fermier s'affiche avec {@link FarmerGolemRenderer} (modèle du golem de cuivre, texture de paille). */
	@Override
	public void onInitializeClient() {
		EntityRendererRegistry.register(GolemFermier.FARMER_GOLEM, FarmerGolemRenderer::new);
	}
}
