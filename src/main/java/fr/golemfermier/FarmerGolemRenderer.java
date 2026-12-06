package fr.golemfermier;

import net.minecraft.client.renderer.entity.CopperGolemRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.CopperGolemRenderState;
import net.minecraft.resources.Identifier;

/** Même modèle et mêmes animations que le golem de cuivre, avec une texture couleur paille. */
public class FarmerGolemRenderer extends CopperGolemRenderer {
	private static final Identifier TEXTURE = GolemFermier.id("textures/entity/farmer_golem.png");

	public FarmerGolemRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public Identifier getTextureLocation(CopperGolemRenderState state) {
		return TEXTURE;
	}
}
