package fr.golemfermier;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.dispenser.DispenseBehaviorIds;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.animal.golem.CopperGolem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;

/**
 * Point d'entrée du mod, commun au client et au serveur : enregistre la créature et son œuf d'apparition.
 * La construction en blocs passe par {@code BlockMixin}, l'affichage par {@link GolemFermierClient}.
 */
public class GolemFermier implements ModInitializer {
	public static final String MOD_ID = "golemfermier";

	/** Le type de créature, de la taille du golem de cuivre, de la catégorie « divers » (ni animal, ni monstre). */
	public static final ResourceKey<EntityType<?>> FARMER_GOLEM_KEY = ResourceKey.create(Registries.ENTITY_TYPE, id("farmer_golem"));
	public static final EntityType<FarmerGolem> FARMER_GOLEM = Registry.register(
			BuiltInRegistries.ENTITY_TYPE,
			FARMER_GOLEM_KEY,
			EntityType.Builder.of(FarmerGolem::new, MobCategory.MISC)
					.sized(0.49F, 0.98F)
					.eyeHeight(0.8125F)
					.clientTrackingRange(10)
					.build(FARMER_GOLEM_KEY));

	/** L'œuf d'apparition, rangé dans l'onglet créatif des œufs, juste après celui du golem de cuivre. */
	public static final ResourceKey<Item> SPAWN_EGG_KEY = ResourceKey.create(Registries.ITEM, id("farmer_golem_spawn_egg"));
	public static final Item FARMER_GOLEM_SPAWN_EGG = Registry.register(
			BuiltInRegistries.ITEM,
			SPAWN_EGG_KEY,
			new SpawnEggItem(new Item.Properties().setId(SPAWN_EGG_KEY).spawns(FARMER_GOLEM).dispensed(DispenseBehaviorIds.SPAWN_EGG)));

	/** Un identifiant dans l'espace de noms du mod, par exemple {@code golemfermier:farmer_golem}. */
	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	/** Donne au golem les caractéristiques du golem de cuivre (vie, vitesse) et place l'œuf dans l'onglet créatif. */
	@Override
	public void onInitialize() {
		FabricDefaultAttributeRegistry.register(FARMER_GOLEM, CopperGolem.createAttributes());
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.SPAWN_EGGS)
				.register(output -> output.insertAfter(Items.COPPER_GOLEM_SPAWN_EGG, FARMER_GOLEM_SPAWN_EGG));
	}
}
