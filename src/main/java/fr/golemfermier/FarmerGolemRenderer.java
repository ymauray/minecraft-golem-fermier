package fr.golemfermier;

import net.minecraft.client.renderer.entity.CopperGolemRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.CopperGolemRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.animal.golem.CopperGolem;

/**
 * Même modèle et mêmes animations que le golem de cuivre, avec une texture couleur paille.
 * La couleur du nez dépend de la spécialisation : rouge pour le blé, brun pour la pomme de terre,
 * orange pour la carotte, pourpre pour la betterave, vert clair pour la canne à sucre, vert vif pour le bambou.
 */
public class FarmerGolemRenderer extends CopperGolemRenderer {
	private static final Identifier TEXTURE = GolemFermier.id("textures/entity/farmer_golem.png");
	private static final Identifier TEXTURE_POTATO = GolemFermier.id("textures/entity/farmer_golem_potato.png");
	private static final Identifier TEXTURE_CARROT = GolemFermier.id("textures/entity/farmer_golem_carrot.png");
	private static final Identifier TEXTURE_BEETROOT = GolemFermier.id("textures/entity/farmer_golem_beetroot.png");
	private static final Identifier TEXTURE_SUGAR_CANE = GolemFermier.id("textures/entity/farmer_golem_sugar_cane.png");
	private static final Identifier TEXTURE_BAMBOO = GolemFermier.id("textures/entity/farmer_golem_bamboo.png");

	public FarmerGolemRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public CopperGolemRenderState createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(CopperGolem entity, CopperGolemRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		if (state instanceof State farmerState && entity instanceof FarmerGolem golem) {
			farmerState.job = golem.getJob();
		}
	}

	@Override
	public Identifier getTextureLocation(CopperGolemRenderState state) {
		FarmerJob job = state instanceof State farmerState ? farmerState.job : FarmerJob.WHEAT;
		return switch (job) {
			case WHEAT -> TEXTURE;
			case POTATO -> TEXTURE_POTATO;
			case CARROT -> TEXTURE_CARROT;
			case BEETROOT -> TEXTURE_BEETROOT;
			case SUGAR_CANE -> TEXTURE_SUGAR_CANE;
			case BAMBOO -> TEXTURE_BAMBOO;
		};
	}

	public static class State extends CopperGolemRenderState {
		public FarmerJob job = FarmerJob.WHEAT;
	}
}
