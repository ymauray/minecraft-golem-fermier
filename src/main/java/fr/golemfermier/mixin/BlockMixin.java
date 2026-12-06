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

/** Quand un joueur pose une meule de foin, on regarde si elle complète un golem fermier. */
@Mixin(Block.class)
public abstract class BlockMixin {
	@Inject(method = "setPlacedBy", at = @At("TAIL"))
	private void golemfermier$checkFarmerGolem(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack, CallbackInfo ci) {
		if (level instanceof ServerLevel serverLevel) {
			FarmerGolemBuilder.trySpawn(serverLevel, pos, state);
		}
	}
}
