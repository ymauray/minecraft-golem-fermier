package fr.golemfermier;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;

/** Construction : bloc de cuivre (n'importe lequel), bloc de redstone, meule de foin, empilés. */
public final class FarmerGolemBuilder {
	private FarmerGolemBuilder() {}

	public static void trySpawn(ServerLevel level, BlockPos hayPos, BlockState hayState) {
		if (!hayState.is(Blocks.HAY_BLOCK)) {
			return;
		}
		BlockPos redstonePos = hayPos.below();
		BlockPos copperPos = redstonePos.below();
		if (!level.getBlockState(redstonePos).is(Blocks.REDSTONE_BLOCK) || !level.getBlockState(copperPos).is(BlockTags.COPPER)) {
			return;
		}
		FarmerGolem golem = GolemFermier.FARMER_GOLEM.create(level, EntitySpawnReason.TRIGGERED);
		if (golem == null) {
			return;
		}
		for (BlockPos pos : new BlockPos[] {hayPos, redstonePos, copperPos}) {
			BlockState old = level.getBlockState(pos);
			level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
			level.levelEvent(LevelEvent.PARTICLES_AND_SOUND_DESTROY_BLOCK, pos, Block.getId(old));
		}
		golem.snapTo(copperPos.getX() + 0.5, copperPos.getY() + 0.05, copperPos.getZ() + 0.5, 0.0F, 0.0F);
		golem.setHome(copperPos);
		level.addFreshEntity(golem);
		golem.playSpawnSound();
		for (BlockPos pos : new BlockPos[] {hayPos, redstonePos, copperPos}) {
			level.updateNeighborsAt(pos, Blocks.AIR);
		}
	}
}
