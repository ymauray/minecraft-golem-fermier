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
 * ne trie pas les coffres en cuivre, et cultive autour de son point d'attache.
 *
 * <p>Cette classe porte ce qui est propre à la créature : son point d'attache, sa spécialisation
 * (choisie par clic droit, sauvegardée et partagée avec le client), son nom et sa sauvegarde.
 * Le travail lui-même est dans {@link FarmerWork}, l'affichage dans {@link FarmerGolemRenderer}.
 */
public class FarmerGolem extends CopperGolem {
	/** Il ne travaille que dans ce rayon autour de son point d'attache. */
	public static final int HOME_RADIUS = 16;

	/** La spécialisation (rang dans {@link FarmerJob}), partagée avec le client pour le nez, l'antenne et le nom. */
	private static final EntityDataAccessor<Integer> DATA_JOB = SynchedEntityData.defineId(FarmerGolem.class, EntityDataSerializers.INT);

	/** Le point d'attache, centre de sa zone de travail ; {@code null} tant qu'il n'a pas été fixé. */
	private @Nullable BlockPos home;
	/** Était-il en laisse au tick précédent ? Pour savoir quand on vient de le détacher. */
	private boolean wasLeashed;

	/** Appelé par le jeu pour toute création : construction, œuf, chargement d'une sauvegarde. */
	public FarmerGolem(EntityType<? extends AbstractGolem> type, Level level) {
		super(type, level);
		((CopperGolemAccessor) this).golemfermier$setNextWeatheringTick(-2L); // comme s'il était ciré : jamais d'oxydation
	}

	/** Déclare la spécialisation parmi les données envoyées au client (blé par défaut). */
	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_JOB, FarmerJob.WHEAT.ordinal());
	}

	/** Le cerveau du golem de cuivre, avec le travail aux champs à la place du tri des coffres en cuivre. */
	@Override
	protected Brain<CopperGolem> makeBrain(Brain.Packed packedBrain) {
		return FarmerGolemAi.PROVIDER.makeBrain(this, packedBrain);
	}

	/** Le point d'attache, ou sa position actuelle s'il n'en a pas encore. */
	public BlockPos getHome() {
		return home != null ? home : blockPosition();
	}

	/** Fixe le point d'attache (à la construction, voir {@link FarmerGolemBuilder}). */
	public void setHome(BlockPos pos) {
		this.home = pos.immutable();
	}

	/** La spécialisation actuelle, lisible côté serveur comme côté client. */
	public FarmerJob getJob() {
		FarmerJob[] jobs = FarmerJob.values();
		int i = entityData.get(DATA_JOB);
		return i >= 0 && i < jobs.length ? jobs[i] : FarmerJob.WHEAT;
	}

	/** Change la spécialisation ; le client en est informé automatiquement. */
	private void setJob(FarmerJob job) {
		entityData.set(DATA_JOB, job.ordinal());
	}

	/** « Golem fermier : blé », etc. Affiché par les mods qui nomment l'entité visée (Jade…) ; un nom donné par étiquette reste prioritaire. */
	@Override
	protected Component getTypeName() {
		return Component.translatable("entity.golemfermier.farmer_golem.job", Component.translatable(getJob().translationKey()));
	}

	/** Côté serveur : fixe le point d'attache au premier tick, et le déplace quand on le détache de la laisse. */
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

	/**
	 * Clic droit d'un joueur. Avec une récolte ou ce qui se plante (blé, graines, carotte…), il change
	 * de spécialisation, avec des particules, un son et un message au-dessus de la barre d'objets.
	 * Le reste est géré comme pour le golem de cuivre (main vide : il donne ce qu'il porte).
	 */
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

	/** Sauvegarde le point d'attache et la spécialisation (par son nom, pour résister à l'ajout de spécialisations). */
	@Override
	public void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		if (home != null) {
			output.store("golemfermier_home", BlockPos.CODEC, home);
		}
		output.putString("golemfermier_job", getJob().serializedName());
	}

	/** Relit la sauvegarde ; le golem de cuivre y relit son oxydation, qu'on désactive de nouveau. */
	@Override
	public void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		home = input.read("golemfermier_home", BlockPos.CODEC).orElse(null);
		setJob(FarmerJob.fromSerializedName(input.getStringOr("golemfermier_job", FarmerJob.WHEAT.serializedName())));
		((CopperGolemAccessor) this).golemfermier$setNextWeatheringTick(-2L);
	}
}
