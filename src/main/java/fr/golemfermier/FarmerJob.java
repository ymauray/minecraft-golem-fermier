package fr.golemfermier;

import java.util.Locale;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.jspecify.annotations.Nullable;

/**
 * Les spécialisations du golem fermier : ce qu'il récolte. On la choisit par clic droit avec la récolte
 * ou ce qui se plante. Il y en a deux sortes : les cultures qu'on replante, récoltées mûres
 * (blé, pomme de terre, carotte, betterave), et les tiges coupées au-dessus de la base (canne, bambou).
 *
 * <p>L'ordre des constantes sert à transmettre la spécialisation au client ; la sauvegarde utilise
 * le nom, on peut donc ajouter une spécialisation n'importe où dans la liste.
 */
public enum FarmerJob {
	// Cultures qu'on replante : produit, plant, ce qui sert à replanter, ce qu'on garde en main gauche.
	WHEAT(Items.WHEAT, Blocks.WHEAT, Items.WHEAT_SEEDS, Items.WHEAT_SEEDS),
	POTATO(Items.POTATO, Blocks.POTATOES, Items.POTATO, Items.POISONOUS_POTATO),
	CARROT(Items.CARROT, Blocks.CARROTS, Items.CARROT, null),
	BEETROOT(Items.BEETROOT, Blocks.BEETROOTS, Items.BEETROOT_SEEDS, Items.BEETROOT_SEEDS),
	// Tiges qu'on coupe au-dessus de la base : produit, tige, hauteur de coupe.
	SUGAR_CANE(Items.SUGAR_CANE, Blocks.SUGAR_CANE, 3),
	BAMBOO(Items.BAMBOO, Blocks.BAMBOO, 10);

	private final Item product;
	private final @Nullable Block crop;
	private final @Nullable Item seed;
	private final @Nullable Item offhand;
	private final @Nullable Block stalk;
	private final int harvestHeight;

	/** Une culture qu'on replante. */
	FarmerJob(Item product, Block crop, Item seed, @Nullable Item offhand) {
		this.product = product;
		this.crop = crop;
		this.seed = seed;
		this.offhand = offhand;
		this.stalk = null;
		this.harvestHeight = 0;
	}

	/** Une tige qu'on coupe au-dessus de la base. */
	FarmerJob(Item product, Block stalk, int harvestHeight) {
		this.product = product;
		this.crop = null;
		this.seed = null;
		this.offhand = null;
		this.stalk = stalk;
		this.harvestHeight = harvestHeight;
	}

	/** L'objet récolté ; c'est aussi lui qui est planté au bout de l'antenne. */
	public Item product() {
		return product;
	}

	/** Cet objet est-il la récolte de cette spécialisation (celle qu'il porte dans la main droite) ? */
	public boolean isProduct(ItemStack stack) {
		return stack.is(product);
	}

	/** Pour les cultures qu'on replante (blé, pomme de terre, carotte, betterave) : le plant ; {@code null} pour les tiges. */
	public @Nullable Block crop() {
		return crop;
	}

	/** L'objet dont une unité est prélevée sur la récolte pour replanter. */
	public @Nullable Item seed() {
		return seed;
	}

	/** Le sous-produit gardé en main gauche (graines en trop, pommes de terre empoisonnées), ou {@code null}. */
	public @Nullable Item offhand() {
		return offhand;
	}

	/**
	 * Pour les tiges (canne à sucre, bambou) : le bloc de la tige, coupée au-dessus de la base.
	 * {@code null} pour les cultures qu'on replante.
	 */
	public @Nullable Block stalk() {
		return stalk;
	}

	/** Hauteur (base comprise) à partir de laquelle une tige est coupée. */
	public int harvestHeight() {
		return harvestHeight;
	}

	/** La spécialisation que donne cet objet (la récolte ou ce qui se plante) au clic droit, ou {@code null}. */
	public static @Nullable FarmerJob fromItem(ItemStack stack) {
		for (FarmerJob job : values()) {
			if (job.isProduct(stack) || (job.seed != null && stack.is(job.seed))) {
				return job;
			}
		}
		return null;
	}

	/** Clé de traduction du nom de la spécialisation (« blé », « canne à sucre »…), dans les fichiers lang. */
	public String translationKey() {
		return "job.golemfermier." + name().toLowerCase(Locale.ROOT);
	}

	/** Nom utilisé dans la sauvegarde (« wheat », « sugar_cane »…). */
	public String serializedName() {
		return name().toLowerCase(Locale.ROOT);
	}

	/** La spécialisation sauvegardée sous ce nom ; le blé si le nom est inconnu. */
	public static FarmerJob fromSerializedName(String name) {
		for (FarmerJob job : values()) {
			if (job.serializedName().equals(name)) {
				return job;
			}
		}
		return WHEAT;
	}
}
