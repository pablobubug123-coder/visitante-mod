package com.exemplo.visitante;

import java.util.HashSet;
import java.util.Set;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;

/** Final bom: os tres diarios levados ate o corpo libertam o jogador. */
class Final {
    static void tentar(ServerPlayer p) {
        Set<Integer> achadas = new HashSet<>();
        for (ItemStack s : p.getInventory().items)
            if (s.hasTag() && s.getTag().contains("vis_pista")) achadas.add(s.getTag().getInt("vis_pista"));
        if (achadas.size() < 3) {
            p.displayClientMessage(Component.literal("§7O corpo está frio. Diários encontrados: " + achadas.size() + "/3"), true);
            return;
        }
        Set<Integer> usadas = new HashSet<>();
        for (ItemStack s : p.getInventory().items)
            if (s.hasTag() && s.getTag().contains("vis_pista") && usadas.add(s.getTag().getInt("vis_pista"))) s.shrink(1);
        Jogo.dados(p).putBoolean("livre", true);
        Jogo.limpar(p);
        Conquistas.dar(p, "livre");
        p.serverLevel().sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1, p.getZ(), 80, 1, 1.5, 1, .05);
        p.level().playSound(null, p.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 1f, 1f);
        p.sendSystemMessage(Component.literal("§bOs diários foram lidos. Ele finalmente pode descansar... e você está livre."));
    }
}
