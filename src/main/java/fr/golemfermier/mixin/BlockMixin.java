package fr.golemfermier.mixin;

import fr.golemfermier.FarmerGolemBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Quand un joueur pose un bloc, on regarde si c'est une meule de foin qui complète un golem fermier.
 * {@code Block.setPlacedBy} est appelé pour tout bloc posé par un joueur (ou une autre créature),
 * mais pas pour les blocs placés par une commande ou un distributeur.
 */
@Mixin(Block.class)
public abstract class BlockMixin {
	/** Ajouté à la fin de {@code setPlacedBy} ; seul le serveur fait apparaître des créatures. */
	@Inject(method = "setPlacedBy", at = @At("TAIL"))
	private void golemfermier$checkFarmerGolem(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack, CallbackInfo ci) {
		if (level instanceof ServerLevel serverLevel) {
			FarmerGolemBuilder.trySpawn(serverLevel, pos, state);
		}
	}
}
