package fr.golemfermier;

import java.util.Locale;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.jspecify.annotations.Nullable;

/** Ce que récolte le golem fermier. On le choisit par clic droit avec l'objet correspondant. */
public enum FarmerJob {
	WHEAT(Items.WHEAT, null, 0),
	SUGAR_CANE(Items.SUGAR_CANE, Blocks.SUGAR_CANE, 3),
	BAMBOO(Items.BAMBOO, Blocks.BAMBOO, 10);

	private final Item product;
	private final @Nullable Block stalk;
	private final int harvestHeight;

	FarmerJob(Item product, @Nullable Block stalk, int harvestHeight) {
		this.product = product;
		this.stalk = stalk;
		this.harvestHeight = harvestHeight;
	}

	/** L'objet récolté, porté dans la main droite. */
	public boolean isProduct(ItemStack stack) {
		return stack.is(product);
	}

	/**
	 * Pour les tiges (canne à sucre, bambou) : le bloc de la tige, coupée au-dessus de la base.
	 * {@code null} pour les cultures qu'on replante (blé).
	 */
	public @Nullable Block stalk() {
		return stalk;
	}

	/** Hauteur (base comprise) à partir de laquelle une tige est coupée. */
	public int harvestHeight() {
		return harvestHeight;
	}

	/** La spécialisation que donne cet objet au clic droit, ou {@code null}. */
	public static @Nullable FarmerJob fromItem(ItemStack stack) {
		if (stack.is(Items.WHEAT_SEEDS)) {
			return WHEAT;
		}
		for (FarmerJob job : values()) {
			if (job.isProduct(stack)) {
				return job;
			}
		}
		return null;
	}

	public String translationKey() {
		return "job.golemfermier." + name().toLowerCase(Locale.ROOT);
	}

	public String serializedName() {
		return name().toLowerCase(Locale.ROOT);
	}

	public static FarmerJob fromSerializedName(String name) {
		for (FarmerJob job : values()) {
			if (job.serializedName().equals(name)) {
				return job;
			}
		}
		return WHEAT;
	}
}
