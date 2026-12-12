package fr.golemfermier;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.model.animal.golem.CopperGolemModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.CopperGolemRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.CopperGolemRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.animal.golem.CopperGolem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * Même modèle et mêmes animations que le golem de cuivre, avec une texture de paille.
 * La couleur du nez dépend de la spécialisation : rouge pour le blé, brun pour la pomme de terre,
 * orange pour la carotte, pourpre pour la betterave, vert clair pour la canne à sucre, vert vif pour le bambou.
 * Au bout de l'antenne (une brindille), la culture de sa spécialisation, comme dans un cadre.
 */
public class FarmerGolemRenderer extends CopperGolemRenderer {
	private static final Identifier TEXTURE = GolemFermier.id("textures/entity/farmer_golem.png");
	private static final Identifier TEXTURE_POTATO = GolemFermier.id("textures/entity/farmer_golem_potato.png");
	private static final Identifier TEXTURE_CARROT = GolemFermier.id("textures/entity/farmer_golem_carrot.png");
	private static final Identifier TEXTURE_BEETROOT = GolemFermier.id("textures/entity/farmer_golem_beetroot.png");
	private static final Identifier TEXTURE_SUGAR_CANE = GolemFermier.id("textures/entity/farmer_golem_sugar_cane.png");
	private static final Identifier TEXTURE_BAMBOO = GolemFermier.id("textures/entity/farmer_golem_bamboo.png");

	/** Taille de la culture sur l'antenne, en blocs (un objet dans un cadre fait 0,5). */
	private static final float CROP_SCALE = 0.45F;

	/**
	 * Les objets affichés, créés au premier affichage : le rendu est construit avant que le jeu
	 * ait fini de définir les objets, et créer un ItemStack à ce moment-là fait planter le chargement.
	 */
	private static final Map<FarmerJob, ItemStack> CROPS = new EnumMap<>(FarmerJob.class);

	private final ItemModelResolver itemModels;

	/** Le rendu du golem de cuivre (modèle, yeux lumineux, objets en main), plus la culture sur l'antenne. */
	public FarmerGolemRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.itemModels = context.getItemModelResolver();
		this.addLayer(new CropOnAntennaLayer(this));
	}

	/** L'état de rendu étendu, avec la spécialisation et la culture à dessiner. */
	@Override
	public CopperGolemRenderState createRenderState() {
		return new State();
	}

	/**
	 * Recopie, à chaque image, ce qu'il faut savoir du golem pour le dessiner : le jeu sépare la lecture
	 * de l'entité et le dessin. On y ajoute la spécialisation et le modèle de la culture.
	 */
	@Override
	public void extractRenderState(CopperGolem entity, CopperGolemRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		if (state instanceof State farmerState && entity instanceof FarmerGolem golem) {
			farmerState.job = golem.getJob();
			if (state.blockOnAntenna.isEmpty()) {
				itemModels.updateForNonLiving(farmerState.crop, CROPS.computeIfAbsent(farmerState.job, job -> new ItemStack(job.product())), ItemDisplayContext.FIXED, entity);
			} else {
				farmerState.crop.clear(); // un coquelicot posé sur l'antenne prend la place de la culture
			}
		}
	}

	/** Une texture par spécialisation : elles ne diffèrent que par la couleur du nez. */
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

	/** L'état de rendu du golem de cuivre, plus la spécialisation et le modèle de la culture sur l'antenne. */
	public static class State extends CopperGolemRenderState {
		public FarmerJob job = FarmerJob.WHEAT;
		public final ItemStackRenderState crop = new ItemStackRenderState();
	}

	/** Dessine la culture plantée au bout de la brindille, là où le golem de cuivre a sa boule. */
	private static class CropOnAntennaLayer extends RenderLayer<CopperGolemRenderState, CopperGolemModel> {
		CropOnAntennaLayer(RenderLayerParent<CopperGolemRenderState, CopperGolemModel> parent) {
			super(parent);
		}

		/** Rien à dessiner si un coquelicot occupe l'antenne (la culture est alors vide). */
		@Override
		public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, CopperGolemRenderState state, float yRot, float xRot) {
			if (!(state instanceof State farmerState) || farmerState.crop.isEmpty()) {
				return;
			}
			poseStack.pushPose();
			// Point d'ancrage du coquelicot (1,75 bloc au-dessus de la tête, axe y vers le bas),
			// ramené au sommet de la brindille (9/16 au-dessus de la tête), objet centré juste au-dessus.
			getParentModel().applyBlockOnAntennaTransform(poseStack);
			poseStack.translate(0.0F, 1.75F - 9.0F / 16.0F - CROP_SCALE / 2.0F, 0.0F);
			poseStack.rotateDegrees(Axis.ZP, 180.0F); // remet l'objet à l'endroit
			poseStack.scale(CROP_SCALE, CROP_SCALE, CROP_SCALE);
			farmerState.crop.submit(poseStack, collector, lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
			poseStack.popPose();
		}
	}
}
