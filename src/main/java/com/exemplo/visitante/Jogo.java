package com.exemplo.visitante;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

import net.minecraft.commands.Commands;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.network.PacketDistributor;

public class Jogo {
    record Pedido(String nome, int qtd, Predicate<ItemStack> serve) {}

    // Troque aqui o que ele pede em cada dia
    static final Pedido[] PEDIDOS = {
            new Pedido("tábuas de madeira", 64, s -> s.is(ItemTags.PLANKS)),
            new Pedido("pedregulhos", 32, s -> s.is(Items.COBBLESTONE)),
            new Pedido("barras de ferro", 8, s -> s.is(Items.IRON_INGOT)),
    };
    static final int TEMPO = 20 * 60;          // 1 minuto
    static final int ESPERA = 20 * 60;         // espera antes de cada visita
    static final double VELOCIDADE = 0.23;     // perseguição (blocos por tick)

    static class Estado {
        Visitante ele;
        int espera = ESPERA, tempo, entregue, proximoBip, saida, morte;
        boolean missao;
    }

    static final Map<UUID, Estado> ESTADOS = new HashMap<>();

    static CompoundTag dados(Player p) {
        CompoundTag raiz = p.getPersistentData();
        CompoundTag fixo = raiz.getCompound(Player.PERSISTED_NBT_TAG);
        raiz.put(Player.PERSISTED_NBT_TAG, fixo);
        if (!fixo.contains("visitante")) fixo.put("visitante", new CompoundTag());
        return fixo.getCompound("visitante");
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || !p.isAlive() || p.isSpectator()) return;
        CompoundTag d = dados(p);
        if (d.getBoolean("fim")) return;
        long hoje = p.server.overworld().getDayTime() / 24000;
        if (!d.contains("inicio")) d.putLong("inicio", hoje);
        long dia = hoje - d.getLong("inicio") + 1;
        int feitas = d.getInt("feitas");
        Estado s = ESTADOS.computeIfAbsent(p.getUUID(), k -> new Estado());

        if (s.morte > 0) {                       // susto na tela, depois morte
            if (--s.morte == 0) {
                p.hurt(p.damageSources().genericKill(), Float.MAX_VALUE);
                limpar(p);
            }
            return;
        }
        if (s.saida > 0) {                       // comemorando antes de ir embora
            if (s.ele != null) {
                p.serverLevel().sendParticles(ParticleTypes.HEART, s.ele.getX(), s.ele.getY() + 2.4, s.ele.getZ(), 1, .4, .2, .4, 0);
                s.ele.setPos(s.ele.getX(), s.ele.getY() + (s.saida % 10 < 5 ? .08 : -.08), s.ele.getZ());
            }
            if (--s.saida == 0) limpar(p);
            return;
        }
        if (feitas >= PEDIDOS.length) {
            if (dia >= 4) perseguir(p, s, d);
            return;
        }
        if (!s.missao) {
            if (dia > feitas && --s.espera <= 0) comecar(p, s, feitas);
            return;
        }

        garantirPerto(p, s);
        olhar(s.ele, p);
        Pedido ped = PEDIDOS[feitas];
        if (--s.tempo <= 0) {
            assustar(p, s);
            return;
        }
        p.displayClientMessage(Component.literal("§cEntregue: " + ped.qtd() + " " + ped.nome() + " (" + s.entregue + "/"
                + ped.qtd() + ")  §f" + (s.tempo + 19) / 20 + "s  §7[clique direito nele]"), true);
        if (--s.proximoBip <= 0) {
            float avanco = 1f - (float) s.tempo / TEMPO;
            s.proximoBip = Math.max(3, (int) (24 - feitas * 4 - 18 * avanco));
            p.playNotifySound(SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.HOSTILE, 1f, .7f + 1.3f * avanco);
        }
    }

    static void comecar(ServerPlayer p, Estado s, int n) {
        limpar(p.getUUID(), s);
        s.missao = true;
        s.tempo = TEMPO;
        s.entregue = 0;
        s.proximoBip = 80;                       // deixa a fala terminar
        aparecer(p, s, 3);
        legenda(p, "Me traga " + PEDIDOS[n].qtd() + " " + PEDIDOS[n].nome());
    }

    static void perseguir(ServerPlayer p, Estado s, CompoundTag d) {
        if (s.ele == null || !s.ele.isAlive() || s.ele.level() != p.level()) {
            if (s.ele != null) s.ele.discard();
            aparecer(p, s, 20);
            legenda(p, "Agora entregue VOCÊ. CORRA!");
        }
        Vec3 dir = p.position().subtract(s.ele.position());
        if (dir.length() < 1.3) {
            d.putBoolean("fim", true);
            assustar(p, s);
            return;
        }
        if (dir.length() > 48) {                 // fugiu demais: ele reaparece atrás
            colocarPerto(p, s.ele, 24);
            return;
        }
        s.ele.setPos(s.ele.position().add(dir.normalize().scale(VELOCIDADE)));
        olhar(s.ele, p);
    }

    static void aparecer(ServerPlayer p, Estado s, double dist) {
        s.ele = Mod_.VISITANTE.get().create(p.serverLevel());
        colocarPerto(p, s.ele, dist);
        p.serverLevel().addFreshEntity(s.ele);
        tocar(p, Mod_.OLA.get());
    }

    static void colocarPerto(ServerPlayer p, Visitante v, double dist) {
        Vec3 olhar = Vec3.directionFromRotation(0, p.getYRot());
        double lado = dist > 5 ? -1 : 1;         // na perseguição ele surge por trás
        v.setPos(p.getX() + olhar.x * dist * lado, p.getY(), p.getZ() + olhar.z * dist * lado);
        olhar(v, p);
    }

    static void garantirPerto(ServerPlayer p, Estado s) {
        if (s.ele == null || !s.ele.isAlive() || s.ele.level() != p.level()) {
            if (s.ele != null) s.ele.discard();
            aparecer(p, s, 3);
        } else if (s.ele.distanceToSqr(p) > 100) {
            colocarPerto(p, s.ele, 3);
        }
    }

    static void olhar(Visitante v, Player p) {
        float yaw = (float) (Math.toDegrees(Math.atan2(p.getZ() - v.getZ(), p.getX() - v.getX())) - 90);
        v.setYRot(yaw);
        v.setYBodyRot(yaw);
        v.setYHeadRot(yaw);
    }

    static void entregar(ServerPlayer p, Visitante v) {
        Estado s = ESTADOS.get(p.getUUID());
        if (s == null || s.ele != v || !s.missao || s.morte > 0) return;
        CompoundTag d = dados(p);
        int n = d.getInt("feitas");
        if (n >= PEDIDOS.length) return;
        Pedido ped = PEDIDOS[n];
        ItemStack item = p.getMainHandItem();
        if (!ped.serve().test(item)) return;
        int usar = Math.min(item.getCount(), ped.qtd() - s.entregue);
        item.shrink(usar);
        s.entregue += usar;
        if (s.entregue >= ped.qtd()) {
            d.putInt("feitas", n + 1);
            s.missao = false;
            s.saida = 60;
            tocar(p, Mod_.ALEGRIA.get());
            legenda(p, "Obrigado! :D");
        }
    }

    static void assustar(ServerPlayer p, Estado s) {
        s.missao = false;
        s.morte = 45;
        Mod_.REDE.send(PacketDistributor.PLAYER.with(() -> p), new Mod_.Susto());
        tocar(p, Mod_.RISADA.get());
    }

    static void tocar(ServerPlayer p, SoundEvent som) {
        p.playNotifySound(som, SoundSource.HOSTILE, 1f, 1f);
    }

    static void legenda(ServerPlayer p, String t) {
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(Component.empty()));
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(Component.literal("§4" + t)));
    }

    static void limpar(UUID id, Estado s) {
        if (s.ele != null) s.ele.discard();
        s.ele = null;
    }

    static void limpar(ServerPlayer p) {
        Estado s = ESTADOS.remove(p.getUUID());
        if (s != null) limpar(p.getUUID(), s);
    }

    @SubscribeEvent
    public static void morreu(net.minecraftforge.event.entity.living.LivingDeathEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) limpar(p);
    }

    @SubscribeEvent
    public static void saiu(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) limpar(p);
    }

    static void chamar(ServerPlayer p) {
        limpar(p);
        CompoundTag d = dados(p);
        d.putBoolean("fim", false);
        if (d.getInt("feitas") >= PEDIDOS.length) d.putInt("feitas", 0);
        d.putLong("inicio", p.server.overworld().getDayTime() / 24000 - d.getInt("feitas"));
        Estado s = new Estado();
        s.espera = 1;
        ESTADOS.put(p.getUUID(), s);
    }

    @SubscribeEvent
    public static void comandos(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("visitante").requires(c -> c.hasPermission(2))
                .then(Commands.literal("missao").executes(c -> {
                    chamar(c.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("perseguir").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    limpar(p);
                    CompoundTag d = dados(p);
                    d.putBoolean("fim", false);
                    d.putInt("feitas", PEDIDOS.length);
                    d.putLong("inicio", p.server.overworld().getDayTime() / 24000 - 3);
                    return 1;
                }))
                .then(Commands.literal("reiniciar").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    limpar(p);
                    CompoundTag d = dados(p);
                    d.getAllKeys().stream().toList().forEach(d::remove);
                    return 1;
                })));
    }
}
