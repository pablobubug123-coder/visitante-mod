package com.exemplo.visitante;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;

/** Antes de ele aparecer: tochas piscam, portas abrem e passos se aproximam. */
class Suspense {
    static void rodar(ServerPlayer p) {
        ServerLevel l = p.serverLevel();
        BlockPos c = p.blockPosition();
        int tochas = 0, portas = 0;
        for (BlockPos pos : BlockPos.betweenClosed(c.offset(-10, -3, -10), c.offset(10, 4, 10))) {
            BlockState estado = l.getBlockState(pos);
            boolean tocha = estado.is(Blocks.TORCH) || estado.is(Blocks.WALL_TORCH)
                    || estado.is(Blocks.SOUL_TORCH) || estado.is(Blocks.SOUL_WALL_TORCH);
            if (tocha && tochas < 8) {
                tochas++;
                piscar(l, pos.immutable(), estado);
            } else if (estado.is(BlockTags.WOODEN_DOORS) && portas < 2
                    && estado.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER && !estado.getValue(DoorBlock.OPEN)) {
                portas++;
                ((DoorBlock) estado.getBlock()).setOpen(null, l, estado, pos.immutable(), true);
            }
        }
        // passos vindo de tras, cada vez mais perto
        Vec3 atras = Vec3.directionFromRotation(0, p.getYRot()).scale(-1);
        for (int i = 0; i < 6; i++) {
            final double dist = 9 - i * 1.3;
            Agenda.em(10 * (i + 1), () -> l.playSound(null, p.getX() + atras.x * dist, p.getY(), p.getZ() + atras.z * dist,
                    Mod_.PASSOS.get(), SoundSource.HOSTILE, 1f, .7f));
        }
    }

    /** Apaga, acende, apaga de novo e so volta bem depois. */
    static void piscar(ServerLevel l, BlockPos pos, BlockState estado) {
        apagar(l, pos);
        Agenda.em(10, () -> acender(l, pos, estado));
        Agenda.em(20, () -> {
            if (l.getBlockState(pos).is(estado.getBlock())) apagar(l, pos);
        });
        Agenda.em(400, () -> acender(l, pos, estado));
    }

    static void apagar(ServerLevel l, BlockPos pos) {
        l.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        l.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, .6f, 1f);
    }

    static void acender(ServerLevel l, BlockPos pos, BlockState estado) {
        if (l.getBlockState(pos).isAir()) l.setBlock(pos, estado, 3);
    }
}
