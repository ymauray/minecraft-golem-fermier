package fr.golemfermier;

import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.entity.EntityRenderers;

/** Point d'entrée côté client : déclare comment afficher le golem fermier. */
public class GolemFermierClient implements ClientModInitializer {
	/** Le golem fermier s'affiche avec {@link FarmerGolemRenderer} (modèle du golem de cuivre, texture de paille). */
	@Override
	public void onInitializeClient() {
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, GolemFermier.FARMER_GOLEM, FarmerGolemRenderer::new);
	}
}
