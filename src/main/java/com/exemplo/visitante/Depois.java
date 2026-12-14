package com.exemplo.visitante;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.network.PacketDistributor;

/** Dia 5 em diante: mensagens, animais mortos e a visita noturna que escuta. */
public class Depois {
    static class Medidor { float voz, barulho; boolean caca; int t, proxima = 200; }
    static final Map<UUID, Medidor> MEDIDORES = new HashMap<>();
    static final String[] MENSAGENS = {"erro: mundo_corrompido", "Eu ainda estou aqui.", "N̷ã̷o̷ ̷d̷u̷r̷m̷a̷",
            "jogador nao encontrado", "Os animais gritaram seu nome.", "§k##########§r SOCORRO", "Fale mais baixo..."};

    static Medidor de(ServerPlayer p) { return MEDIDORES.computeIfAbsent(p.getUUID(), k -> new Medidor()); }

    static void ouvir(ServerPlayer p, int nivel) {
        if (p != null && nivel > 20) de(p).voz += (nivel - 20) / 4f;
    }

    static void tick(ServerPlayer p, Jogo.Estado s, long dia) {
        Medidor m = de(p);
        var l = p.serverLevel();
        m.t++;
        if (--m.proxima <= 0) {
            m.proxima = 500 + p.getRandom().nextInt(500);
            p.sendSystemMessage(Component.literal("§4" + MENSAGENS[p.getRandom().nextInt(MENSAGENS.length)]));
        }
        if (m.t % 400 == 1) for (int i = 0; i < 3; i++) animalMorto(p);

        long hora = p.server.overworld().getDayTime() % 24000;
        if (hora < 13000 || hora > 23000) {             // de dia ele some
            if (s.ele != null) Jogo.sumir(s);
            m.voz = m.barulho = 0;
            m.caca = false;
            return;
        }
        if (s.ele == null || !s.ele.isAlive() || s.ele.level() != l) {
            Jogo.sumir(s);
            Jogo.observarDeLonge(p, s);
            if (s.ele == null) return;
            m.voz = m.barulho = 0;
            m.caca = false;
        }
        s.vigia = 0;
        Jogo.olhar(s.ele, p);
        if (m.t % 5 == 0) Mod_.REDE.send(PacketDistributor.PLAYER.with(() -> p), new Mod_.Fase(5));

        if (!m.caca) {
            if (p.isSprinting()) m.barulho += 1.2f;
            if (!p.onGround() && !p.isInWater()) m.barulho += .5f;
            m.voz = Math.max(0, m.voz - .35f);
            m.barulho = Math.max(0, m.barulho - .3f);
            p.displayClientMessage(Component.literal("§fVOZ " + barra(m.voz) + "   §fBARULHO " + barra(m.barulho)), true);
            if (m.voz >= 100 || m.barulho >= 100) {
                m.caca = true;
                Jogo.legenda(p, "Eu OUVI você.");
                Jogo.tocar(p, Mod_.RISADA.get());
            }
        } else {
            Vec3 dir = p.position().subtract(s.ele.position());
            if (dir.length() < 1.3) {
                m.caca = false;
                m.voz = m.barulho = 0;
                Jogo.assustar(p, s);
                return;
            }
            s.ele.setPos(s.ele.position().add(dir.normalize().scale(.24)));
        }
    }

    static String barra(float v) {
        int n = Math.min(10, (int) (v / 10));
        return (n > 6 ? "§c" : "§a") + "|".repeat(n) + "§8" + "|".repeat(10 - n);
    }

    static void animalMorto(ServerPlayer p) {
        var l = p.serverLevel();
        if (l.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(40), e -> e.getTags().contains("vis_morto")).size() >= 10)
            return;
        EntityType<?>[] tipos = {EntityType.COW, EntityType.CHICKEN, EntityType.PIG, EntityType.SHEEP};
        int x = p.getBlockX() + p.getRandom().nextInt(17) - 8, z = p.getBlockZ() + p.getRandom().nextInt(17) - 8;
        var pos = new BlockPos(x, l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
        if (tipos[p.getRandom().nextInt(4)].create(l) instanceof Mob a) {
            a.setPos(pos.getX() + .5, pos.getY(), pos.getZ() + .5);
            a.setNoAi(true);
            a.setSilent(true);
            a.setInvulnerable(true);
            a.setPersistenceRequired();
            a.setCustomName(Component.literal("Dinnerbone"));   // vira de cabeca para baixo
            a.addTag("vis_morto");
            l.addFreshEntity(a);
        }
    }

    @SubscribeEvent
    public static void quebrou(BlockEvent.BreakEvent e) {
        if (e.getPlayer() instanceof ServerPlayer p) de(p).barulho += 14;
    }

    @SubscribeEvent
    public static void colocou(BlockEvent.EntityPlaceEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) de(p).barulho += 10;
    }
}
