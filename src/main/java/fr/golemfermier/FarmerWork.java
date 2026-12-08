package fr.golemfermier;

import com.google.common.collect.ImmutableMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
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
 * récolter le blé mûr (et replanter) ou la canne à sucre haute de 3 blocs (en laissant la base),
 * ranger la récolte dans un coffre, sinon flâner près de chez lui.
 * La récolte est portée dans la main droite, les graines en trop dans la main gauche.
 */
public class FarmerWork extends Behavior<CopperGolem> {
	private static final int VERTICAL_RADIUS = 4;
	private static final int MAX_CARRIED = 32;          // part ranger au-delà (récolte, main droite)
	private static final int CANE_HEIGHT = 3;           // la canne est coupée quand elle atteint cette hauteur
	private static final int MAX_SEEDS = 64;            // graines en trop, main gauche
	private static final int MAX_TICKS_PER_TARGET = 200; // 10 s pour atteindre une cible, sinon abandon
	private static final long FORGET_AFTER = 1200L;      // une cible abandonnée est ignorée 1 min
	private static final int STROLL_RADIUS = 5;          // flânerie autour du point d'attache
	private static final float SPEED = 1.0F;

	private enum Task { IDLE, HARVEST, DEPOSIT, STROLL }

	private final Map<BlockPos, Long> ignored = new HashMap<>();
	private Task task = Task.IDLE;
	private @Nullable BlockPos target;
	private int ticksOnTarget;
	private int actionTicks;
	private long nextDecision;
	private @Nullable Container openContainer;

	public FarmerWork() {
		super(ImmutableMap.of(
				MemoryModuleType.IS_PANICKING, MemoryStatus.VALUE_ABSENT,
				MemoryModuleType.WALK_TARGET, MemoryStatus.REGISTERED,
				MemoryModuleType.LOOK_TARGET, MemoryStatus.REGISTERED
		), Integer.MAX_VALUE);
	}

	@Override
	protected boolean checkExtraStartConditions(ServerLevel level, CopperGolem body) {
		return body instanceof FarmerGolem && !body.isLeashed() && !body.isPassenger();
	}

	@Override
	protected boolean canStillUse(ServerLevel level, CopperGolem body, long timestamp) {
		return !body.isLeashed() && !body.isPassenger() && !body.isPanicking();
	}

	@Override
	protected void start(ServerLevel level, CopperGolem body, long timestamp) {
		setTask(body, Task.IDLE, null);
		nextDecision = 0;
	}

	@Override
	protected void stop(ServerLevel level, CopperGolem body, long timestamp) {
		closeContainer(body);
		setTask(body, Task.IDLE, null);
		body.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
		body.getBrain().eraseMemory(MemoryModuleType.LOOK_TARGET);
	}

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
			case DEPOSIT -> tickDeposit(level, golem, now);
			case STROLL -> {
				if (!golem.getBrain().hasMemoryValue(MemoryModuleType.WALK_TARGET) || ++ticksOnTarget > MAX_TICKS_PER_TARGET) {
					idle(golem, now + 40 + level.getRandom().nextInt(80));
				}
			}
		}
	}

	// ---------------------------------------------------------------- décision

	private void decide(ServerLevel level, FarmerGolem golem, long now) {
		ignored.values().removeIf(until -> until < now);
		BlockPos crop = canCarryMore(golem) ? findRipe(level, golem) : null;
		if (crop != null) {
			setTask(golem, Task.HARVEST, crop);
			return;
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

	private void idle(FarmerGolem golem, long next) {
		setTask(golem, Task.IDLE, null);
		nextDecision = next;
	}

	private void setTask(CopperGolem golem, Task newTask, @Nullable BlockPos newTarget) {
		task = newTask;
		target = newTarget;
		ticksOnTarget = 0;
		actionTicks = 0;
		golem.setState(CopperGolemState.IDLE);
		if (newTarget != null) {
			// Le blé se récolte en marchant dessus ; la canne, depuis le bord (elle borde souvent l'eau).
			boolean onTheCrop = newTask == Task.HARVEST && ((FarmerGolem) golem).getJob() == FarmerJob.WHEAT;
			int closeEnough = onTheCrop ? 0 : 1;
			BehaviorUtils.setWalkAndLookTargetMemories(golem, newTarget, SPEED, closeEnough);
		}
	}

	private void giveUp(ServerLevel level, FarmerGolem golem, long now) {
		if (target != null) {
			ignored.put(target, now + FORGET_AFTER);
		}
		idle(golem, now);
	}

	// ---------------------------------------------------------------- récolte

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
		double reach = job == FarmerJob.WHEAT ? 1.0 : 1.6;
		if (isNear(golem, target, reach, 1.5)) {
			golem.getNavigation().stop();
			golem.getBrain().setMemory(MemoryModuleType.LOOK_TARGET, new BlockPosTracker(job == FarmerJob.WHEAT ? target : target.above()));
			switch (job) {
				case WHEAT -> harvestWheat(level, golem, target);
				case SUGAR_CANE -> harvestSugarCane(level, golem, target);
			}
			golem.setState(CopperGolemState.GETTING_ITEM);
			actionTicks = 15;
		} else if (++ticksOnTarget > MAX_TICKS_PER_TARGET) {
			giveUp(level, golem, now);
		} else if (!golem.getBrain().hasMemoryValue(MemoryModuleType.WALK_TARGET)) {
			BehaviorUtils.setWalkAndLookTargetMemories(golem, target, SPEED, job == FarmerJob.WHEAT ? 0 : 1);
		}
	}

	private static void harvestWheat(ServerLevel level, FarmerGolem golem, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		List<ItemStack> drops = Block.getDrops(state, level, pos, null, golem, ItemStack.EMPTY);

		boolean hasSeed = false;
		ItemStack hand = golem.getMainHandItem();
		ItemStack seeds = golem.getOffhandItem();
		for (ItemStack drop : drops) {
			ItemStack rest = drop.copy();
			if (rest.is(Items.WHEAT_SEEDS) && !hasSeed) {
				hasSeed = true; // une graine sert à replanter
				rest.shrink(1);
			}
			if (rest.isEmpty()) {
				continue;
			}
			if (rest.is(Items.WHEAT)) {
				hand = merge(hand, rest, MAX_CARRIED * 2);
			} else if (rest.is(Items.WHEAT_SEEDS)) {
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

	/** Coupe la canne au-dessus de la base (de haut en bas, pour que rien ne tombe) et garde la récolte en main. */
	private static void harvestSugarCane(ServerLevel level, FarmerGolem golem, BlockPos base) {
		BlockPos top = base.above();
		while (level.getBlockState(top.above()).is(Blocks.SUGAR_CANE)) {
			top = top.above();
		}
		ItemStack hand = golem.getMainHandItem();
		for (BlockPos p = top; p.getY() > base.getY(); p = p.below()) {
			BlockState state = level.getBlockState(p);
			for (ItemStack drop : Block.getDrops(state, level, p, null, golem, ItemStack.EMPTY)) {
				if (drop.is(Items.SUGAR_CANE)) {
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

	private @Nullable BlockPos findRipe(ServerLevel level, FarmerGolem golem) {
		FarmerJob job = golem.getJob();
		BlockPos home = golem.getHome();
		BlockPos from = golem.blockPosition();
		BlockPos best = null;
		double bestDist = Double.MAX_VALUE;
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		int r = FarmerGolem.HOME_RADIUS;
		for (int dy = -VERTICAL_RADIUS; dy <= VERTICAL_RADIUS; dy++) {
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					p.set(home.getX() + dx, home.getY() + dy, home.getZ() + dz);
					if (!level.isLoaded(p) || !isRipe(level, p, job)) {
						continue;
					}
					double dist = p.distSqr(from);
					if (dist < bestDist && !ignored.containsKey(p)) {
						best = p.immutable();
						bestDist = dist;
					}
				}
			}
		}
		return best;
	}

	/** Blé : le plant mûr. Canne à sucre : la base (posée sur autre chose que de la canne) d'une tige assez haute. */
	private static boolean isRipe(ServerLevel level, BlockPos pos, FarmerJob job) {
		BlockState state = level.getBlockState(pos);
		return switch (job) {
			case WHEAT -> state.is(Blocks.WHEAT) && state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state);
			case SUGAR_CANE -> state.is(Blocks.SUGAR_CANE) && !level.getBlockState(pos.below()).is(Blocks.SUGAR_CANE)
					&& level.getBlockState(pos.above(CANE_HEIGHT - 1)).is(Blocks.SUGAR_CANE)
					&& level.getBlockState(pos.above()).is(Blocks.SUGAR_CANE);
		};
	}

	private static boolean canCarryMore(FarmerGolem golem) {
		ItemStack hand = golem.getMainHandItem();
		ItemStack off = golem.getOffhandItem();
		// S'il porte encore la récolte d'une ancienne spécialisation, il va d'abord la ranger.
		boolean handOk = hand.isEmpty() || (golem.getJob().isProduct(hand) && hand.getCount() < MAX_CARRIED);
		boolean offOk = off.isEmpty() || (off.is(Items.WHEAT_SEEDS) && off.getCount() < MAX_SEEDS);
		return handOk && offOk;
	}

	/** Ce qu'il porte et qu'il faut ranger : la main droite d'abord, sinon la gauche. */
	private static ItemStack firstCarried(CopperGolem golem) {
		return !golem.getMainHandItem().isEmpty() ? golem.getMainHandItem() : golem.getOffhandItem();
	}

	// ---------------------------------------------------------------- rangement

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

	private static boolean isNear(CopperGolem golem, BlockPos pos, double horizontal, double vertical) {
		double dx = golem.getX() - (pos.getX() + 0.5);
		double dz = golem.getZ() - (pos.getZ() + 0.5);
		double dy = golem.getY() - pos.getY();
		return dx * dx + dz * dz <= horizontal * horizontal && Math.abs(dy) <= vertical;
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
						&& level.getBlockState(p.below()).isFaceSturdy(level, p.below(), net.minecraft.core.Direction.UP)) {
					return p;
				}
			}
		}
		return null;
	}
}
