package fr.golemfermier;

import java.util.Locale;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/** Ce que récolte le golem fermier. On le choisit par clic droit avec l'objet correspondant. */
public enum FarmerJob {
	WHEAT,
	SUGAR_CANE;

	/** L'objet récolté, porté dans la main droite. */
	public boolean isProduct(ItemStack stack) {
		return switch (this) {
			case WHEAT -> stack.is(Items.WHEAT);
			case SUGAR_CANE -> stack.is(Items.SUGAR_CANE);
		};
	}

	/** La spécialisation que donne cet objet au clic droit, ou {@code null}. */
	public static @Nullable FarmerJob fromItem(ItemStack stack) {
		if (stack.is(Items.WHEAT) || stack.is(Items.WHEAT_SEEDS)) {
			return WHEAT;
		}
		if (stack.is(Items.SUGAR_CANE)) {
			return SUGAR_CANE;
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
