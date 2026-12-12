package fr.golemfermier;

import fr.golemfermier.mixin.CopperGolemAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.animal.golem.AbstractGolem;
import net.minecraft.world.entity.animal.golem.CopperGolem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * Golem fermier : un golem de cuivre (même modèle, mêmes animations) qui ne s'oxyde pas,
 * ne trie pas les coffres en cuivre, et récolte le blé (ou la canne à sucre) autour de son point d'attache.
 */
public class FarmerGolem extends CopperGolem {
	/** Il ne travaille que dans ce rayon autour de son point d'attache. */
	public static final int HOME_RADIUS = 16;

	/** La spécialisation, partagée avec le client pour la couleur du nez. */
	private static final EntityDataAccessor<Integer> DATA_JOB = SynchedEntityData.defineId(FarmerGolem.class, EntityDataSerializers.INT);

	private @Nullable BlockPos home;
	private boolean wasLeashed;

	public FarmerGolem(EntityType<? extends AbstractGolem> type, Level level) {
		super(type, level);
		((CopperGolemAccessor) this).golemfermier$setNextWeatheringTick(-2L); // comme s'il était ciré : jamais d'oxydation
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_JOB, FarmerJob.WHEAT.ordinal());
	}

	@Override
	protected Brain<CopperGolem> makeBrain(Brain.Packed packedBrain) {
		return FarmerGolemAi.PROVIDER.makeBrain(this, packedBrain);
	}

	public BlockPos getHome() {
		return home != null ? home : blockPosition();
	}

	public void setHome(BlockPos pos) {
		this.home = pos.immutable();
	}

	public FarmerJob getJob() {
		FarmerJob[] jobs = FarmerJob.values();
		int i = entityData.get(DATA_JOB);
		return i >= 0 && i < jobs.length ? jobs[i] : FarmerJob.WHEAT;
	}

	private void setJob(FarmerJob job) {
		entityData.set(DATA_JOB, job.ordinal());
	}

	/** « Golem fermier : blé », etc. Affiché par les mods qui nomment l'entité visée (Jade…) ; un nom donné par étiquette reste prioritaire. */
	@Override
	protected Component getTypeName() {
		return Component.translatable("entity.golemfermier.farmer_golem.job", Component.translatable(getJob().translationKey()));
	}

	@Override
	public void tick() {
		super.tick();
		if (level() instanceof ServerLevel) {
			if (home == null) {
				home = blockPosition(); // point d'attache = lieu de création
			}
			boolean leashed = isLeashed();
			if (wasLeashed && !leashed) {
				home = blockPosition(); // détaché : nouveau point d'attache
			}
			wasLeashed = leashed;
		}
	}

	@Override
	public InteractionResult mobInteract(Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		// Pas de cire ni de grattage : il ne s'oxyde jamais.
		if (stack.is(Items.HONEYCOMB) || stack.is(ItemTags.AXES)) {
			return InteractionResult.PASS;
		}
		FarmerJob newJob = FarmerJob.fromItem(stack);
		if (newJob != null) {
			if (level() instanceof ServerLevel level) {
				setJob(newJob);
				level.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY() + 0.8, getZ(), 8, 0.3, 0.3, 0.3, 0.0);
				playSound(SoundEvents.COPPER_GOLEM_ITEM_GET);
				player.sendOverlayMessage(Component.translatable("message.golemfermier.job", Component.translatable(newJob.translationKey())));
			}
			return InteractionResult.SUCCESS;
		}
		return super.mobInteract(player, hand);
	}

	@Override
	public void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		if (home != null) {
			output.store("golemfermier_home", BlockPos.CODEC, home);
		}
		output.putString("golemfermier_job", getJob().serializedName());
	}

	@Override
	public void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		home = input.read("golemfermier_home", BlockPos.CODEC).orElse(null);
		setJob(FarmerJob.fromSerializedName(input.getStringOr("golemfermier_job", FarmerJob.WHEAT.serializedName())));
		((CopperGolemAccessor) this).golemfermier$setNextWeatheringTick(-2L);
	}
}
