package fr.golemfermier;

import com.google.common.collect.ImmutableList;
import com.mojang.datafixers.util.Pair;
import java.util.List;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.ActivityData;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.behavior.AnimalPanic;
import net.minecraft.world.entity.ai.behavior.CountDownCooldownTicks;
import net.minecraft.world.entity.ai.behavior.InteractWithDoor;
import net.minecraft.world.entity.ai.behavior.LookAtTargetSink;
import net.minecraft.world.entity.ai.behavior.MoveToTargetSink;
import net.minecraft.world.entity.ai.behavior.SetEntityLookTargetSometimes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.sensing.SensorType;
import net.minecraft.world.entity.animal.golem.CopperGolem;
import net.minecraft.world.entity.schedule.Activity;

/**
 * Cerveau du golem fermier : celui du golem de cuivre, avec le travail aux champs à la place du tri.
 *
 * <p>Le cerveau de Minecraft est fait d'« activités » qui regroupent des comportements. L'activité
 * CORE tourne toujours (paniquer quand on est frappé, marcher, regarder, ouvrir les portes) ;
 * l'activité IDLE porte le travail ({@link FarmerWork}) et, quand il n'a rien à faire, l'envie de
 * regarder les joueurs proches.
 */
public final class FarmerGolemAi {
	/** Les capteurs : les créatures proches (pour regarder les joueurs) et qui l'a frappé (pour paniquer). */
	public static final Brain.Provider<CopperGolem> PROVIDER = Brain.provider(
			List.of(SensorType.NEAREST_LIVING_ENTITIES, SensorType.HURT_BY), body -> activities());

	private FarmerGolemAi() {} // pas d'instance

	/** Les activités et leurs comportements, par priorité (0 avant 1). */
	private static List<ActivityData<CopperGolem>> activities() {
		ActivityData<CopperGolem> core = ActivityData.create(Activity.CORE, 0, ImmutableList.of(
				new AnimalPanic<>(1.5F),
				new LookAtTargetSink(45, 90),
				new MoveToTargetSink(),
				InteractWithDoor.create(),
				new CountDownCooldownTicks(MemoryModuleType.GAZE_COOLDOWN_TICKS)));
		ActivityData<CopperGolem> idle = ActivityData.create(Activity.IDLE, ImmutableList.of(
				Pair.of(0, new FarmerWork()),
				Pair.of(1, SetEntityLookTargetSometimes.create(EntityTypes.PLAYER, 6.0F, UniformInt.of(40, 80)))));
		return List.of(core, idle);
	}
}
