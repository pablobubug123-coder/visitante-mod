package com.exemplo.visitante;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

/** A cada dia que passa, a grama e as plantas em volta vao morrendo. */
class Corrupcao {
    static void tick(ServerPlayer p, long dia) {
        if (dia < 2 || p.tickCount % 20 != 0 || p.level().dimension() != Level.OVERWORLD) return;
        ServerLevel l = p.serverLevel();
        var r = p.getRandom();
        int n = (int) Math.min(30, dia * 4);
        for (int i = 0; i < n; i++) {
            int x = p.getBlockX() + r.nextInt(49) - 24, z = p.getBlockZ() + r.nextInt(49) - 24;
            if (!l.hasChunkAt(new BlockPos(x, 64, z))) continue;
            int y = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            BlockPos chao = new BlockPos(x, y - 1, z), acima = new BlockPos(x, y, z);
            var em_cima = l.getBlockState(acima);
            if (em_cima.is(BlockTags.FLOWERS) || em_cima.is(Blocks.GRASS) || em_cima.is(Blocks.FERN)) {
                l.setBlockAndUpdate(acima, dia >= 3 ? Blocks.DEAD_BUSH.defaultBlockState() : Blocks.AIR.defaultBlockState());
            } else if (l.getBlockState(chao).is(Blocks.GRASS_BLOCK)) {
                var novo = dia >= 5 && r.nextInt(3) == 0 ? Blocks.CRIMSON_NYLIUM
                        : dia >= 3 && r.nextBoolean() ? Blocks.DIRT : Blocks.COARSE_DIRT;
                l.setBlockAndUpdate(chao, novo.defaultBlockState());
            }
        }
    }
}
