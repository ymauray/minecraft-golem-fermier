package fr.golemfermier.mixin;

import net.minecraft.world.entity.animal.golem.CopperGolem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Donne accès au champ privé {@code nextWeatheringTick} du golem de cuivre : l'heure de jeu de sa
 * prochaine étape d'oxydation. La valeur -2 est celle d'un golem ciré, qui ne s'oxyde jamais ;
 * le golem fermier la reçoit à sa création et à chaque chargement (voir {@link fr.golemfermier.FarmerGolem}).
 */
@Mixin(CopperGolem.class)
public interface CopperGolemAccessor {
	/** Le préfixe {@code golemfermier$} évite tout conflit avec un autre mod qui ajouterait la même méthode. */
	@Accessor("nextWeatheringTick")
	void golemfermier$setNextWeatheringTick(long value);
}
