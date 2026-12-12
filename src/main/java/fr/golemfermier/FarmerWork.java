package fr.golemfermier;

import com.google.common.collect.ImmutableMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.ai.behavior.BehaviorUtils;
import net.minecraft.world.entity.ai.behavior.BlockPosTracker;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.animal.golem.CopperGolem;
import net.minecraft.world.entity.animal.golem.CopperGolemState;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.gameevent.GameEvent;
import org.jspecify.annotations.Nullable;

/**
 * Tout le travail du golem fermier, autour de son point d'attache :
 * <ul>
 *   <li>récolter le blé, les pommes de terre, les carottes ou les betteraves mûrs, et replanter ;</li>
 *   <li>ou couper la canne à sucre et le bambou assez hauts, en laissant la base ;</li>
 *   <li>pour les cultures replantées, appliquer la poudre d'os prise dans le coffre où il vient de ranger
 *       sa récolte (16 au plus par voyage) aux plants qui ne sont pas encore mûrs ;</li>
 *   <li>ranger la récolte dans un coffre de sa zone ;</li>
 *   <li>sinon, flâner près de chez lui.</li>
 * </ul>
 * La récolte est portée dans la main droite, les graines en trop dans la main gauche.
 *
 * <p>C'est un seul comportement du cerveau (voir {@link FarmerGolemAi}), qui tourne en continu.
 * Il enchaîne des tâches ({@link Task}) : à chaque fin de tâche, {@link #decide} choisit la suivante
 * par ordre de priorité. Chaque tâche a une cible (un plant, un coffre, un endroit) ; une cible
 * qu'il n'arrive pas à atteindre est ignorée une minute.
 */
public class FarmerWork extends Behavior<CopperGolem> {
	private static final int VERTICAL_RADIUS = 4;          // zone de travail : ±4 blocs en hauteur
	private static final int MAX_CARRIED = 32;          // part ranger au-delà (récolte, main droite)
	private static final int MAX_STALK = 16;            // hauteur maximale d'une tige (bambou)
	private static final int MAX_SEEDS = 64;            // graines en trop, main gauche
	private static final int MAX_BONE_MEAL = 16;        // poudre d'os prise par voyage
	private static final int MAX_TICKS_PER_TARGET = 200; // 10 s pour atteindre une cible, sinon abandon
	private static final long FORGET_AFTER = 1200L;      // une cible abandonnée est ignorée 1 min
	private static final int STROLL_RADIUS = 5;          // flânerie autour du point d'attache
	private static final float SPEED = 1.0F;              // vitesse de marche

	/** Ce que le golem est en train de faire. */
	private enum Task {
		/** Rien : il attend {@link #nextDecision} pour choisir la tâche suivante. */
		IDLE,
		/** Il va vers un plant mûr (ou la base d'une tige) pour le récolter. */
		HARVEST,
		/** Il va vers un plant pas encore mûr pour y appliquer la poudre d'os qu'il tient. */
		FERTILIZE,
		/** Il va vers un coffre pour y ranger ce qu'il porte. */
		DEPOSIT,
		/** Il marche vers un endroit au hasard près de chez lui. */
		STROLL
	}

	/** Cibles abandonnées (injoignables, coffre plein) et l'heure de jeu jusqu'à laquelle les ignorer. */
	private final Map<BlockPos, Long> ignored = new HashMap<>();
	private Task task = Task.IDLE;
	/** La cible de la tâche en cours : plant, base de tige, coffre ou endroit de flânerie. */
	private @Nullable BlockPos target;
	/** Temps passé à essayer d'atteindre la cible, pour abandonner au-delà de {@link #MAX_TICKS_PER_TARGET}. */
	private int ticksOnTarget;
	/** Une fois la cible atteinte : durée de l'action (animation de coupe, ouverture du coffre…). */
	private int actionTicks;
	/** Heure de jeu à partir de laquelle choisir une nouvelle tâche quand il ne fait rien. */
	private long nextDecision;
	/** Le coffre qu'il a ouvert, pour le refermer quoi qu'il arrive (voir {@link #stop}). */
	private @Nullable Container openContainer;

	/**
	 * Le comportement ne démarre que si le golem ne panique pas ; il gère lui-même ses déplacements
	 * (WALK_TARGET) et son regard (LOOK_TARGET), exécutés par les comportements de base du cerveau.
	 */
	public FarmerWork() {
		super(ImmutableMap.of(
				MemoryModuleType.IS_PANICKING, MemoryStatus.VALUE_ABSENT,
				MemoryModuleType.WALK_TARGET, MemoryStatus.REGISTERED,
				MemoryModuleType.LOOK_TARGET, MemoryStatus.REGISTERED
		), Integer.MAX_VALUE);
	}

	/** Il ne travaille pas quand on le tient en laisse (on le déplace) ni quand il est monté dans un véhicule. */
	@Override
	protected boolean checkExtraStartConditions(ServerLevel level, CopperGolem body) {
		return body instanceof FarmerGolem && !body.isLeashed() && !body.isPassenger();
	}

	/** Il s'interrompt aussi quand il panique (il a été frappé) : {@link #stop} referme alors le coffre. */
	@Override
	protected boolean canStillUse(ServerLevel level, CopperGolem body, long timestamp) {
		return !body.isLeashed() && !body.isPassenger() && !body.isPanicking();
	}

	/** Au (re)démarrage, il choisit tout de suite quoi faire. */
	@Override
	protected void start(ServerLevel level, CopperGolem body, long timestamp) {
		setTask(body, Task.IDLE, null);
		nextDecision = 0;
	}

	/** À l'arrêt : ne pas laisser un coffre ouvert ni une marche en cours. */
	@Override
	protected void stop(ServerLevel level, CopperGolem body, long timestamp) {
		closeContainer(body);
		setTask(body, Task.IDLE, null);
		body.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
		body.getBrain().eraseMemory(MemoryModuleType.LOOK_TARGET);
	}

	/** Appelé à chaque tick tant que le comportement tourne : fait avancer la tâche en cours. */
	@Override
	protected void tick(ServerLevel level, CopperGolem body, long now) {
		FarmerGolem golem = (FarmerGolem) body;
		switch (task) {
			case IDLE -> {
				if (now >= nextDecision) {
					decide(level, golem, now);
				}
			}
			case HARVEST -> tickHarvest(level, golem, now);
			case FERTILIZE -> tickFertilize(level, golem, now);
			case DEPOSIT -> tickDeposit(level, golem, now);
			case STROLL -> {
				if (!golem.getBrain().hasMemoryValue(MemoryModuleType.WALK_TARGET) || ++ticksOnTarget > MAX_TICKS_PER_TARGET) {
					idle(golem, now + 40 + level.getRandom().nextInt(80));
				}
			}
		}
	}

	// ---------------------------------------------------------------- décision

	/**
	 * Choisit la tâche suivante, par ordre de priorité : récolter s'il a de la place, appliquer la poudre
	 * d'os qu'il tient, ranger ce qu'il porte, sinon rentrer ou flâner. Sans rien à faire, il patiente
	 * 2 à 5 secondes avant de regarder de nouveau.
	 */
	private void decide(ServerLevel level, FarmerGolem golem, long now) {
		ignored.values().removeIf(until -> until < now);
		BlockPos crop = canCarryMore(golem) ? findRipe(level, golem) : null;
		if (crop != null) {
			setTask(golem, Task.HARVEST, crop);
			return;
		}
		if (golem.getMainHandItem().is(Items.BONE_MEAL) && golem.getJob().crop() != null) {
			BlockPos growing = findGrowing(level, golem);
			if (growing != null) {
				setTask(golem, Task.FERTILIZE, growing);
				return;
			}
			// Plus rien à faire pousser : il rapporte la poudre qui reste.
		}
		ItemStack carried = firstCarried(golem);
		if (!carried.isEmpty()) {
			BlockPos chest = findChest(level, golem, carried);
			if (chest != null) {
				setTask(golem, Task.DEPOSIT, chest);
				return;
			}
		}
		// Rien à faire : retour au bercail ou petite flânerie autour du point d'attache.
		BlockPos home = golem.getHome();
		boolean farFromHome = golem.blockPosition().distSqr(home) > STROLL_RADIUS * STROLL_RADIUS;
		if (farFromHome || level.getRandom().nextInt(3) == 0) {
			BlockPos spot = farFromHome ? home : randomSpotNear(level, home);
			if (spot != null) {
				setTask(golem, Task.STROLL, spot);
				return;
			}
		}
		idle(golem, now + 40 + level.getRandom().nextInt(60));
	}

	/** Ne fait plus rien jusqu'à {@code next} (heure de jeu), puis choisit une nouvelle tâche. */
	private void idle(FarmerGolem golem, long next) {
		setTask(golem, Task.IDLE, null);
		nextDecision = next;
	}

	/** Passe à une nouvelle tâche, remet les compteurs à zéro et part vers la cible s'il y en a une. */
	private void setTask(CopperGolem golem, Task newTask, @Nullable BlockPos newTarget) {
		task = newTask;
		target = newTarget;
		ticksOnTarget = 0;
		actionTicks = 0;
		golem.setState(CopperGolemState.IDLE);
		if (newTarget != null) {
			walkToTarget(golem);
		}
	}

	/**
	 * Envoie le golem vers la cible. Les cultures replantées se récoltent (ou reçoivent la poudre d'os)
	 * en marchant dessus ; la canne et le bambou, depuis une case libre à côté (la canne borde l'eau,
	 * et le bambou bloque le passage). Pour un coffre ou un endroit, il suffit d'arriver à un bloc près.
	 */
	private void walkToTarget(CopperGolem golem) {
		if (target == null) {
			return;
		}
		if (task == Task.HARVEST && ((FarmerGolem) golem).getJob().stalk() != null) {
			BlockPos spot = standSpot((ServerLevel) golem.level(), target, golem.blockPosition());
			if (spot != null) {
				BehaviorUtils.setWalkAndLookTargetMemories(golem, spot, SPEED, 0);
				return;
			}
		}
		boolean onTheCrop = task == Task.HARVEST || task == Task.FERTILIZE;
		BehaviorUtils.setWalkAndLookTargetMemories(golem, target, SPEED, onTheCrop ? 0 : 1);
	}

	/** La case libre (8 voisines) d'où atteindre {@code pos}, la plus proche de {@code from} ; {@code null} s'il n'y en a pas. */
	private static @Nullable BlockPos standSpot(ServerLevel level, BlockPos pos, BlockPos from) {
		BlockPos best = null;
		double bestDist = Double.MAX_VALUE;
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				BlockPos p = pos.offset(dx, 0, dz);
				if ((dx == 0 && dz == 0) || !canStand(level, p)) {
					continue;
				}
				double dist = p.distSqr(from);
				if (dist < bestDist) {
					best = p;
					bestDist = dist;
				}
			}
		}
		return best;
	}

	/** Une case où le golem peut se tenir : vide sur deux blocs de haut, sans eau, sur un sol solide. */
	private static boolean canStand(ServerLevel level, BlockPos p) {
		return level.isLoaded(p)
				&& level.getBlockState(p).getCollisionShape(level, p).isEmpty()
				&& level.getFluidState(p).isEmpty()
				&& level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()
				&& level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP);
	}

	/** Cible injoignable : il l'ignore pendant {@link #FORGET_AFTER} et passe à autre chose. */
	private void giveUp(ServerLevel level, FarmerGolem golem, long now) {
		if (target != null) {
			ignored.put(target, now + FORGET_AFTER);
		}
		idle(golem, now);
	}

	// ---------------------------------------------------------------- récolte

	/**
	 * Récolte : marcher jusqu'au plant, couper, puis une courte animation. Si le plant n'est plus mûr
	 * entre-temps (un joueur l'a récolté), il choisit autre chose.
	 */
	private void tickHarvest(ServerLevel level, FarmerGolem golem, long now) {
		if (target == null) {
			idle(golem, now);
			return;
		}
		if (actionTicks > 0) { // petite animation après la coupe
			if (--actionTicks == 0) {
				idle(golem, now);
			}
			return;
		}
		FarmerJob job = golem.getJob();
		if (!isRipe(level, target, job)) {
			idle(golem, now);
			return;
		}
		// Tige : il suffit d'être sur une case voisine (la tige ou ses voisines le tiennent souvent à distance).
		boolean inReach = job.stalk() == null ? isNear(golem, target, 1.0, 1.5) : isNextTo(golem, target);
		if (inReach) {
			golem.getNavigation().stop();
			golem.getBrain().setMemory(MemoryModuleType.LOOK_TARGET, new BlockPosTracker(job.stalk() == null ? target : target.above()));
			if (job.stalk() == null) {
				harvestCrop(level, golem, target);
			} else {
				harvestStalk(level, golem, target, job.stalk());
			}
			golem.setState(CopperGolemState.GETTING_ITEM);
			actionTicks = 15;
		} else if (++ticksOnTarget > MAX_TICKS_PER_TARGET) {
			giveUp(level, golem, now);
		} else if (!golem.getBrain().hasMemoryValue(MemoryModuleType.WALK_TARGET)) {
			walkToTarget(golem);
		}
	}

	/** Récolte un plant mûr, en garde une graine (ou une pomme de terre, une carotte) pour replanter. */
	private static void harvestCrop(ServerLevel level, FarmerGolem golem, BlockPos pos) {
		FarmerJob job = golem.getJob();
		BlockState state = level.getBlockState(pos);
		List<ItemStack> drops = Block.getDrops(state, level, pos, null, golem, ItemStack.EMPTY);

		boolean hasSeed = false;
		ItemStack hand = golem.getMainHandItem();
		ItemStack seeds = golem.getOffhandItem();
		for (ItemStack drop : drops) {
			ItemStack rest = drop.copy();
			if (job.seed() != null && rest.is(job.seed()) && !hasSeed) {
				hasSeed = true; // une unité sert à replanter
				rest.shrink(1);
			}
			if (rest.isEmpty()) {
				continue;
			}
			if (job.isProduct(rest)) {
				hand = merge(hand, rest, MAX_CARRIED * 2);
			} else if (job.offhand() != null && rest.is(job.offhand())) {
				seeds = merge(seeds, rest, MAX_SEEDS); // au-delà de 64, le surplus est perdu
			}
		}

		level.levelEvent(LevelEvent.PARTICLES_AND_SOUND_DESTROY_BLOCK, pos, Block.getId(state));
		BlockState replanted = hasSeed ? ((CropBlock) state.getBlock()).getStateForAge(0) : Blocks.AIR.defaultBlockState();
		level.setBlockAndUpdate(pos, replanted);
		level.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(golem, replanted));
		if (hasSeed) {
			level.playSound(null, pos, SoundEvents.CROP_PLANTED, SoundSource.BLOCKS, 1.0F, 1.0F);
		}
		if (!hand.isEmpty()) {
			golem.setItemSlot(EquipmentSlot.MAINHAND, hand);
			golem.setGuaranteedDrop(EquipmentSlot.MAINHAND); // il lâche sa récolte s'il meurt
		}
		if (!seeds.isEmpty()) {
			golem.setItemSlot(EquipmentSlot.OFFHAND, seeds);
			golem.setGuaranteedDrop(EquipmentSlot.OFFHAND);
		}
	}

	/** Coupe la tige au-dessus de la base (de haut en bas, pour que rien ne tombe) et garde la récolte en main. */
	private static void harvestStalk(ServerLevel level, FarmerGolem golem, BlockPos base, Block stalk) {
		BlockPos top = base.above(stalkHeight(level, base, stalk) - 1);
		ItemStack hand = golem.getMainHandItem();
		for (BlockPos p = top; p.getY() > base.getY(); p = p.below()) {
			BlockState state = level.getBlockState(p);
			for (ItemStack drop : Block.getDrops(state, level, p, null, golem, ItemStack.EMPTY)) {
				if (golem.getJob().isProduct(drop)) {
					hand = merge(hand, drop, MAX_CARRIED * 2);
				}
			}
			level.levelEvent(LevelEvent.PARTICLES_AND_SOUND_DESTROY_BLOCK, p, Block.getId(state));
			level.setBlockAndUpdate(p, Blocks.AIR.defaultBlockState());
			level.gameEvent(GameEvent.BLOCK_DESTROY, p, GameEvent.Context.of(golem, state));
		}
		if (!hand.isEmpty()) {
			golem.setItemSlot(EquipmentSlot.MAINHAND, hand);
			golem.setGuaranteedDrop(EquipmentSlot.MAINHAND);
		}
	}

	/** Ajoute {@code add} à {@code into} (même objet), sans dépasser {@code max}. */
	private static ItemStack merge(ItemStack into, ItemStack add, int max) {
		if (into.isEmpty()) {
			ItemStack copy = add.copy();
			copy.setCount(Math.min(copy.getCount(), max));
			return copy;
		}
		if (ItemStack.isSameItemSameComponents(into, add)) {
			into.setCount(Math.min(max, into.getCount() + add.getCount()));
		}
		return into;
	}

	/** Le plant mûr (ou la base de tige assez haute) le plus proche, à récolter. */
	private @Nullable BlockPos findRipe(ServerLevel level, FarmerGolem golem) {
		FarmerJob job = golem.getJob();
		BlockPos from = golem.blockPosition();
		// Une tige entourée d'autres tiges (bambou serré) est hors d'atteinte : inutile d'essayer.
		return findNearest(level, golem, p -> isRipe(level, p, job) && (job.stalk() == null || standSpot(level, p, from) != null));
	}

	/** Le bloc le plus proche du golem, dans sa zone et non ignoré, qui vérifie {@code test}. */
	private @Nullable BlockPos findNearest(ServerLevel level, FarmerGolem golem, Predicate<BlockPos> test) {
		BlockPos from = golem.blockPosition();
		BlockPos[] best = {null};
		double[] bestDist = {Double.MAX_VALUE};
		forEachInZone(level, golem, p -> {
			double dist = p.distSqr(from);
			if (dist < bestDist[0] && !ignored.containsKey(p) && test.test(p)) {
				best[0] = p.immutable();
				bestDist[0] = dist;
			}
		});
		return best[0];
	}

	/** Chaque bloc chargé de la zone de travail (rayon 16 autour du point d'attache, 4 en hauteur). */
	private static void forEachInZone(ServerLevel level, FarmerGolem golem, Consumer<BlockPos> action) {
		BlockPos home = golem.getHome();
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		int r = FarmerGolem.HOME_RADIUS;
		for (int dy = -VERTICAL_RADIUS; dy <= VERTICAL_RADIUS; dy++) {
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					p.set(home.getX() + dx, home.getY() + dy, home.getZ() + dz);
					if (level.isLoaded(p)) {
						action.accept(p);
					}
				}
			}
		}
	}

	/**
	 * Blé, pomme de terre, carotte, betterave : le plant mûr. Canne à sucre, bambou : la base d'une tige (posée sur autre chose que la tige)
	 * assez haute, ou qui ne peut plus pousser parce qu'un bloc la coiffe.
	 */
	private static boolean isRipe(ServerLevel level, BlockPos pos, FarmerJob job) {
		BlockState state = level.getBlockState(pos);
		Block stalk = job.stalk();
		if (stalk == null) {
			return job.crop() != null && state.is(job.crop()) && state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state);
		}
		if (!state.is(stalk) || level.getBlockState(pos.below()).is(stalk)) {
			return false;
		}
		int height = stalkHeight(level, pos, stalk);
		return height >= job.harvestHeight() || (height >= 2 && !level.getBlockState(pos.above(height)).isAir());
	}

	/** Hauteur de la tige qui part de {@code base}, base comprise. */
	private static int stalkHeight(ServerLevel level, BlockPos base, Block stalk) {
		int height = 1;
		while (height < MAX_STALK && level.getBlockState(base.above(height)).is(stalk)) {
			height++;
		}
		return height;
	}

	/**
	 * Peut-il encore récolter ? Oui tant qu'il porte moins de 32 récoltes et de 64 sous-produits,
	 * et rien d'autre (la récolte d'une autre spécialisation, de la poudre d'os).
	 */
	private static boolean canCarryMore(FarmerGolem golem) {
		ItemStack hand = golem.getMainHandItem();
		ItemStack off = golem.getOffhandItem();
		// S'il porte encore la récolte d'une ancienne spécialisation, il va d'abord la ranger.
		boolean handOk = hand.isEmpty() || (golem.getJob().isProduct(hand) && hand.getCount() < MAX_CARRIED);
		Item extra = golem.getJob().offhand();
		boolean offOk = off.isEmpty() || (extra != null && off.is(extra) && off.getCount() < MAX_SEEDS);
		return handOk && offOk;
	}

	/** Ce qu'il porte et qu'il faut ranger : la main droite d'abord, sinon la gauche. */
	private static ItemStack firstCarried(CopperGolem golem) {
		return !golem.getMainHandItem().isEmpty() ? golem.getMainHandItem() : golem.getOffhandItem();
	}

	// ---------------------------------------------------------------- poudre d'os

	/**
	 * Poudre d'os : marcher jusqu'au plant, en appliquer une dose (comme un joueur, avec les particules),
	 * puis une courte animation. Il revient ensuite à {@link #decide}, qui choisit le plant suivant.
	 */
	private void tickFertilize(ServerLevel level, FarmerGolem golem, long now) {
		if (target == null) {
			idle(golem, now);
			return;
		}
		if (actionTicks > 0) { // petite animation après l'application
			if (--actionTicks == 0) {
				idle(golem, now);
			}
			return;
		}
		ItemStack boneMeal = golem.getMainHandItem();
		if (!boneMeal.is(Items.BONE_MEAL) || !isGrowing(level, target, golem.getJob())) {
			idle(golem, now);
			return;
		}
		if (isNear(golem, target, 1.0, 1.5)) {
			golem.getNavigation().stop();
			golem.getBrain().setMemory(MemoryModuleType.LOOK_TARGET, new BlockPosTracker(target));
			if (BoneMealItem.growCrop(boneMeal, level, target)) {
				level.levelEvent(LevelEvent.PARTICLES_AND_SOUND_PLANT_GROWTH, target, 15);
				golem.setItemSlot(EquipmentSlot.MAINHAND, boneMeal.isEmpty() ? ItemStack.EMPTY : boneMeal);
			}
			golem.setState(CopperGolemState.GETTING_ITEM);
			actionTicks = 15;
		} else if (++ticksOnTarget > MAX_TICKS_PER_TARGET) {
			giveUp(level, golem, now);
		} else if (!golem.getBrain().hasMemoryValue(MemoryModuleType.WALK_TARGET)) {
			walkToTarget(golem);
		}
	}

	/** Un plant de la spécialisation qui n'est pas encore mûr. */
	private static boolean isGrowing(ServerLevel level, BlockPos pos, FarmerJob job) {
		BlockState state = level.getBlockState(pos);
		return job.crop() != null && state.is(job.crop()) && state.getBlock() instanceof CropBlock crop && !crop.isMaxAge(state);
	}

	/** Le plant pas encore mûr le plus proche, à faire pousser avec la poudre d'os. */
	private @Nullable BlockPos findGrowing(ServerLevel level, FarmerGolem golem) {
		FarmerJob job = golem.getJob();
		return findNearest(level, golem, p -> isGrowing(level, p, job));
	}

	/**
	 * Poudre d'os qu'il faudrait pour faire mûrir tous les plants de la zone : une dose fait gagner
	 * 2 à 5 stades au blé, à la pomme de terre et à la carotte, mais 0 ou 1 à la betterave.
	 */
	private int boneMealNeeded(ServerLevel level, FarmerGolem golem) {
		FarmerJob job = golem.getJob();
		int[] needed = {0};
		forEachInZone(level, golem, p -> {
			BlockState state = level.getBlockState(p);
			if (isGrowing(level, p, job) && state.getBlock() instanceof CropBlock crop) {
				int missing = crop.getMaxAge() - crop.getAge(state);
				needed[0] += job == FarmerJob.BEETROOT ? (missing * 4 + 2) / 3 : (missing + 2) / 3;
			}
		});
		return needed[0];
	}

	/**
	 * Juste après un dépôt, prend dans ce même coffre la poudre d'os utile, 16 au plus, dans la main droite.
	 * Seulement pour les cultures replantées (le bambou pousse vite, la poudre d'os est sans effet sur
	 * la canne), les mains vides, et s'il n'y a rien de mûr à récolter d'abord.
	 */
	private void takeBoneMeal(ServerLevel level, FarmerGolem golem, Container container) {
		if (golem.getJob().crop() == null || !golem.getMainHandItem().isEmpty() || !golem.getOffhandItem().isEmpty()
				|| findRipe(level, golem) != null) {
			return;
		}
		int wanted = Math.min(MAX_BONE_MEAL, boneMealNeeded(level, golem));
		int taken = 0;
		for (int i = 0; i < container.getContainerSize() && taken < wanted; i++) {
			ItemStack s = container.getItem(i);
			if (s.is(Items.BONE_MEAL)) {
				int n = Math.min(wanted - taken, s.getCount());
				s.shrink(n);
				taken += n;
			}
		}
		if (taken > 0) {
			container.setChanged();
			golem.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BONE_MEAL, taken));
			golem.setGuaranteedDrop(EquipmentSlot.MAINHAND);
			golem.playSound(SoundEvents.COPPER_GOLEM_ITEM_GET);
		}
	}

	// ---------------------------------------------------------------- rangement

	/**
	 * Rangement : marcher jusqu'au coffre, l'ouvrir (animation du golem de cuivre), vider les deux mains,
	 * prendre éventuellement de la poudre d'os, puis refermer. Si le coffre est plein, il en cherchera un autre.
	 */
	private void tickDeposit(ServerLevel level, FarmerGolem golem, long now) {
		if (target == null) {
			idle(golem, now);
			return;
		}
		Container container = containerAt(level, target);
		if (container == null || (firstCarried(golem).isEmpty() && actionTicks == 0)) {
			closeContainer(golem);
			idle(golem, now);
			return;
		}
		if (actionTicks > 0) {
			actionTicks++;
			golem.getBrain().setMemory(MemoryModuleType.LOOK_TARGET, new BlockPosTracker(target));
			if (actionTicks == 10) {
				golem.playSound(SoundEvents.COPPER_GOLEM_ITEM_DROP);
			}
			if (actionTicks == 25) {
				ItemStack left = insert(container, golem.getMainHandItem());
				golem.setItemSlot(EquipmentSlot.MAINHAND, left);
				ItemStack leftSeeds = insert(container, golem.getOffhandItem());
				golem.setItemSlot(EquipmentSlot.OFFHAND, leftSeeds);
				if (!left.isEmpty() || !leftSeeds.isEmpty()) {
					ignored.put(target, now + FORGET_AFTER); // coffre plein : on en cherchera un autre
				} else {
					takeBoneMeal(level, golem, container); // s'il y en a dans ce coffre, sinon on verra au prochain dépôt
				}
			}
			if (actionTicks >= 45) {
				closeContainer(golem);
				idle(golem, now);
			}
			return;
		}
		if (isNear(golem, target, 2.0, 2.0)) {
			golem.getNavigation().stop();
			golem.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
			container.startOpen(golem);
			openContainer = container;
			golem.setOpenedChestPos(target);
			golem.setState(CopperGolemState.DROPPING_ITEM);
			actionTicks = 1;
		} else if (++ticksOnTarget > MAX_TICKS_PER_TARGET) {
			giveUp(level, golem, now);
		} else if (!golem.getBrain().hasMemoryValue(MemoryModuleType.WALK_TARGET)) {
			BehaviorUtils.setWalkAndLookTargetMemories(golem, target, SPEED, 1);
		}
	}

	/** Referme le coffre ouvert (son couvercle se rabat pour les joueurs) et remet le golem au repos. */
	private void closeContainer(CopperGolem golem) {
		if (openContainer != null) {
			if (openContainer.getEntitiesWithContainerOpen().contains(golem)) {
				openContainer.stopOpen(golem);
			}
			openContainer = null;
		}
		golem.clearOpenedChestPos();
		golem.setState(CopperGolemState.IDLE);
	}

	/** Le coffre le plus proche dans la zone, en préférant ceux qui contiennent déjà cet objet. */
	private @Nullable BlockPos findChest(ServerLevel level, FarmerGolem golem, ItemStack stack) {
		BlockPos home = golem.getHome();
		int r = FarmerGolem.HOME_RADIUS;
		BlockPos best = null;
		int bestScore = Integer.MAX_VALUE;
		double bestDist = Double.MAX_VALUE;
		int chunkRadius = Math.floorDiv(r, 16) + 1;
		for (ChunkPos chunkPos : ChunkPos.rangeClosed(ChunkPos.containing(home), chunkRadius).toList()) {
			LevelChunk chunk = level.getChunkSource().getChunkNow(chunkPos.x(), chunkPos.z());
			if (chunk == null) {
				continue;
			}
			for (BlockEntity be : chunk.getBlockEntities().values()) {
				if (!(be instanceof ChestBlockEntity)) {
					continue;
				}
				BlockPos pos = be.getBlockPos();
				if (Math.abs(pos.getX() - home.getX()) > r || Math.abs(pos.getZ() - home.getZ()) > r
						|| Math.abs(pos.getY() - home.getY()) > VERTICAL_RADIUS || ignored.containsKey(pos)) {
					continue;
				}
				Container container = containerAt(level, pos);
				if (container == null) {
					continue;
				}
				int score = score(container, stack);
				double dist = pos.distSqr(golem.blockPosition());
				if (score < bestScore || (score == bestScore && dist < bestDist)) {
					best = pos;
					bestScore = score;
					bestDist = dist;
				}
			}
		}
		return best;
	}

	/** 0 = contient déjà cet objet et a de la place, 1 = a une case vide, MAX = rien ne rentre. */
	private static int score(Container container, ItemStack stack) {
		boolean hasEmpty = false;
		for (int i = 0; i < container.getContainerSize(); i++) {
			ItemStack s = container.getItem(i);
			if (s.isEmpty()) {
				hasEmpty = true;
			} else if (ItemStack.isSameItemSameComponents(s, stack) && s.getCount() < s.getMaxStackSize()) {
				return 0;
			}
		}
		return hasEmpty ? 1 : Integer.MAX_VALUE;
	}

	/** L'inventaire du coffre en {@code pos} (les deux moitiés pour un grand coffre), ou {@code null}. */
	private static @Nullable Container containerAt(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		return state.getBlock() instanceof ChestBlock chest ? ChestBlock.getContainer(chest, state, level, pos, false) : null;
	}

	/** Range la pile : d'abord sur les piles identiques, puis dans les cases vides. Renvoie le reste. */
	private static ItemStack insert(Container container, ItemStack stack) {
		ItemStack rest = stack.copy();
		for (int i = 0; i < container.getContainerSize() && !rest.isEmpty(); i++) {
			ItemStack s = container.getItem(i);
			if (!s.isEmpty() && ItemStack.isSameItemSameComponents(s, rest)) {
				int moved = Math.min(rest.getCount(), s.getMaxStackSize() - s.getCount());
				if (moved > 0) {
					s.grow(moved);
					rest.shrink(moved);
				}
			}
		}
		for (int i = 0; i < container.getContainerSize() && !rest.isEmpty(); i++) {
			if (container.getItem(i).isEmpty()) {
				container.setItem(i, rest);
				rest = ItemStack.EMPTY;
			}
		}
		container.setChanged();
		return rest;
	}

	// ---------------------------------------------------------------- utilitaires

	/** Le golem est-il à moins de {@code horizontal} blocs du centre de {@code pos}, et de {@code vertical} en hauteur ? */
	private static boolean isNear(CopperGolem golem, BlockPos pos, double horizontal, double vertical) {
		double dx = golem.getX() - (pos.getX() + 0.5);
		double dz = golem.getZ() - (pos.getZ() + 0.5);
		double dy = golem.getY() - pos.getY();
		return dx * dx + dz * dz <= horizontal * horizontal && Math.abs(dy) <= vertical;
	}

	/** Sur une des 8 cases voisines de {@code pos} (ou dessus), à un bloc de hauteur près. */
	private static boolean isNextTo(CopperGolem golem, BlockPos pos) {
		BlockPos at = golem.blockPosition();
		return Math.abs(at.getX() - pos.getX()) <= 1 && Math.abs(at.getZ() - pos.getZ()) <= 1 && Math.abs(at.getY() - pos.getY()) <= 1;
	}

	/** Un endroit où se tenir debout, au hasard près du point d'attache. */
	private static @Nullable BlockPos randomSpotNear(ServerLevel level, BlockPos home) {
		for (int attempt = 0; attempt < 8; attempt++) {
			int x = home.getX() + level.getRandom().nextInt(STROLL_RADIUS * 2 + 1) - STROLL_RADIUS;
			int z = home.getZ() + level.getRandom().nextInt(STROLL_RADIUS * 2 + 1) - STROLL_RADIUS;
			for (int y = home.getY() + 2; y >= home.getY() - 2; y--) {
				BlockPos p = new BlockPos(x, y, z);
				if (level.isLoaded(p)
						&& level.getBlockState(p).getCollisionShape(level, p).isEmpty()
						&& level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()
						&& level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)) {
					return p;
				}
			}
		}
		return null;
	}
}
