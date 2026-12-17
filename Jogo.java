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
        int t4;                                  // relogio do dia 4
        int vigia, olhado, pausa = 20 * 90;     // aparições sem pedido
        net.minecraft.core.BlockPos janela;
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
        // relogio proprio: /time set e dormir nao fazem a contagem voltar
        long hora = p.server.overworld().getDayTime();
        long passou = d.contains("ultimo") ? hora - d.getLong("ultimo") : 0;
        if (passou < 0) passou = Math.floorMod(passou, 24000L);
        d.putLong("ultimo", hora);
        d.putLong("relogio", d.getLong("relogio") + passou);
        long dia = d.getLong("relogio") / 24000 + 1;
        if (d.getBoolean("livre")) return;       // final bom: nada mais acontece
        Corrupcao.tick(p, dia);
        if (p.tickCount % 100 == 0) for (int k = 2; k <= Math.min(dia, 5L); k++) Conquistas.dar(p, "dia" + k);
        if (d.contains("larX") && p.tickCount % 40 == 0 && Math.abs(p.getX() - d.getInt("larX")) < 24
                && Math.abs(p.getZ() - d.getInt("larZ")) < 24) Conquistas.dar(p, "lar");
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
            }
            if (--s.saida == 0) limpar(p);
            return;
        }
        if (p.tickCount % 10 == 0)                  // o vermelho cresce com os dias
            Mod_.REDE.send(PacketDistributor.PLAYER.with(() -> p), new Mod_.Fase(10 + (int) Math.min(8, dia - 1)));
        if (dia >= 4 && p.tickCount % 60 == 0) Depois.animalMorto(p);
        if (dia >= 2 && !d.getBoolean("lar") && p.level() == p.server.overworld()) {
            d.putBoolean("lar", true);
            Lar.construir(p, 90);
        }
        if (dia >= 5) {                          // o mundo se corrompe
            s.missao = false;
            Depois.tick(p, s, dia);
            return;
        }
        if (dia == 4 && !s.missao) {             // dia 4: persegue mesmo com pedido faltando
            if (s.vigia > 0) sumir(s);
            if (!d.getBoolean("fim")) perseguir(p, s, d);
            return;
        }
        if (!s.missao) {
            if (feitas < PEDIDOS.length && dia > feitas && --s.espera <= 0) comecar(p, s, feitas);
            else if (dia <= 3) rondar(p, s);
            else if (s.vigia > 0) sumir(s);
            return;
        }

        garantirPerto(p, s);
        olhar(s.ele, p);
        Pedido ped = PEDIDOS[feitas];
        if (--s.tempo <= 0) {
            assustar(p, s);
            return;
        }
        if (s.tempo <= 200 && s.tempo % 5 == 0)       // últimos 10 segundos
            Mod_.REDE.send(PacketDistributor.PLAYER.with(() -> p), new Mod_.Susto(true));
        p.displayClientMessage(Component.literal("§cEntregue: " + ped.qtd() + " " + ped.nome() + " (" + s.entregue + "/"
                + ped.qtd() + ")  §f" + (s.tempo + 19) / 20 + "s  §7[clique direito nele]"), true);
        if (--s.proximoBip <= 0) {
            float avanco = 1f - (float) s.tempo / TEMPO;
            s.proximoBip = Math.max(3, (int) (24 - feitas * 4 - 18 * avanco));
            p.playNotifySound(SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.HOSTILE, 1f, .7f + 1.3f * avanco);
        }
    }

    static void comecar(ServerPlayer p, Estado s, int n) {
        sumir(s);
        s.missao = true;
        s.tempo = TEMPO;
        s.entregue = 0;
        s.proximoBip = 80;                       // deixa a fala terminar
        aparecer(p, s, 3);
        legenda(p, "Me traga " + PEDIDOS[n].qtd() + " " + PEDIDOS[n].nome());
    }

    static final int FIM_MUSICA = 100, FIM_LEMBRANCA = 200, FIM_MORRA = 240, CACADA = 20 * 90;
    static final String[] FALAS = {"Ele sofreu...", "Agora é a sua vez de morrer!", "Seu... seu DESGRAÇADO!",
            "Não adianta correr!"};

    static void perseguir(ServerPlayer p, Estado s, CompoundTag d) {
        int t = ++s.t4;
        int fase = t < FIM_MUSICA ? 1 : t < FIM_LEMBRANCA ? 2 : t < FIM_MORRA ? 3 : 4;
        if (t % 5 == 1) Mod_.REDE.send(PacketDistributor.PLAYER.with(() -> p), new Mod_.Fase(fase));
        if (fase < 4) return;

        if (s.ele == null || !s.ele.isAlive() || s.ele.level() != p.level()) {
            if (s.ele != null) s.ele.discard();
            aparecer(p, s, 10);
            var olho = Vec3.directionFromRotation(0, p.getYRot());   // surge NA FRENTE do jogador
            s.ele.setPos(p.getX() + olho.x * 10, p.getY(), p.getZ() + olho.z * 10);
            s.ele.modo(Visitante.TRANSFORMANDO);
            tocar(p, Mod_.RISADA.get());
            olhar(s.ele, p);
        }
        int correndo = t - FIM_MORRA;
        int resta = CACADA - correndo;
        if (correndo % 120 == 1) legenda(p, FALAS[(correndo / 120) % FALAS.length]);
        p.displayClientMessage(Component.literal("§4§lSOBREVIVA... SE PUDER  §f" + Math.max(0, (resta + 19) / 20) + "s"), true);
        if (resta <= 200 && resta % 5 == 0)
            Mod_.REDE.send(PacketDistributor.PLAYER.with(() -> p), new Mod_.Susto(true));

        Vec3 dir = p.position().subtract(s.ele.position());
        if (dir.length() < 1.3 || resta <= 0) {
            d.putBoolean("fim", true);
            sumir(s);
            s.t4 = 0;
            Mod_.REDE.send(PacketDistributor.PLAYER.with(() -> p), new Mod_.Fase(6));   // I AM GOD
            return;
        }
        if (dir.length() > 48) {                 // fugiu demais: ele reaparece atrás
            colocarPerto(p, s.ele, 24);
            return;
        }
        double vel = VELOCIDADE - .04 + .09 * correndo / CACADA;   // vai ficando rapido
        if (s.ele.modo() == Visitante.TRANSFORMANDO) {
            p.serverLevel().sendParticles(ParticleTypes.LARGE_SMOKE, s.ele.getX(), s.ele.getY() + 1.2, s.ele.getZ(),
                    6, .5, 1, .5, .02);
            if (correndo >= 60) s.ele.modo(Visitante.TRANSFORMADO);
        }
        if (correndo > 75) s.ele.setPos(s.ele.position().add(dir.normalize().scale(vel)));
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

    static void sumir(Estado s) {
        if (s.ele != null) {
            if (s.ele.level() instanceof net.minecraft.server.level.ServerLevel l)
                l.sendParticles(ParticleTypes.LARGE_SMOKE, s.ele.getX(), s.ele.getY() + 1, s.ele.getZ(), 20, .3, .8, .3, .01);
            s.ele.discard();
        }
        s.ele = null;
        s.vigia = 0;
        s.olhado = 0;
        s.janela = null;
    }

    static boolean noite(ServerPlayer p) {
        long hora = p.server.overworld().getDayTime() % 24000;
        return hora > 13000 && hora < 23000;
    }

    /** De quando em quando ele só observa. À noite, procura uma janela. */
    static void rondar(ServerPlayer p, Estado s) {
        if (s.vigia > 0) {
            if (s.ele == null || !s.ele.isAlive() || s.ele.level() != p.level()) {
                sumir(s);
                return;
            }
            olhar(s.ele, p);
            Vec3 ate = s.ele.position().add(0, 1.4, 0).subtract(p.getEyePosition());
            if (p.getViewVector(1f).dot(ate.normalize()) > .96) s.olhado++;
            boolean perto = s.ele.distanceToSqr(p) < 9
                    || (s.janela != null && s.janela.distToCenterSqr(p.position()) < 6);
            if (--s.vigia <= 0 || s.olhado > 50 || perto) sumir(s);
            return;
        }
        if (s.pausa == 60) Suspense.rodar(p);
        if (--s.pausa > 0) return;
        boolean escuro = noite(p);
        // à noite a cada 40-80 s; de dia a cada 2-4 min
        int base = escuro ? 20 * 40 : 20 * 120;
        s.pausa = base + p.getRandom().nextInt(base);
        if (!(escuro && espiarJanela(p, s))) observarDeLonge(p, s);
    }

    static boolean espiarJanela(ServerPlayer p, Estado s) {
        var l = p.serverLevel();
        var centro = p.blockPosition();
        var achadas = new java.util.ArrayList<net.minecraft.core.BlockPos[]>();
        for (var pos : net.minecraft.core.BlockPos.betweenClosed(centro.offset(-10, 0, -10), centro.offset(10, 3, 10))) {
            var bloco = l.getBlockState(pos);
            if (!bloco.is(net.minecraftforge.common.Tags.Blocks.GLASS) && !bloco.is(net.minecraftforge.common.Tags.Blocks.GLASS_PANES))
                continue;
            var lado = net.minecraft.core.Direction.getNearest(pos.getX() + .5 - p.getX(), 0, pos.getZ() + .5 - p.getZ());
            var fora = pos.relative(lado).below();
            // do lado de fora: espaço livre e céu aberto um pouco adiante
            if (l.getBlockState(fora).getCollisionShape(l, fora).isEmpty()
                    && l.getBlockState(fora.above()).getCollisionShape(l, fora.above()).isEmpty()
                    && l.canSeeSky(fora.relative(lado, 2).above()))
                achadas.add(new net.minecraft.core.BlockPos[]{pos.immutable(), fora});
        }
        if (achadas.isEmpty()) return false;
        var escolha = achadas.get(p.getRandom().nextInt(achadas.size()));
        vigiar(p, s, Vec3.atBottomCenterOf(escolha[1]), 20 * 25);
        s.janela = escolha[0];
        p.playNotifySound(SoundEvents.GLASS_HIT, SoundSource.HOSTILE, 1f, .6f);
        return true;
    }

    static void observarDeLonge(ServerPlayer p, Estado s) {
        var l = p.serverLevel();
        for (int i = 0; i < 12; i++) {
            double ang = p.getRandom().nextDouble() * Math.PI * 2;
            int x = (int) Math.floor(p.getX() + Math.cos(ang) * 16);
            int z = (int) Math.floor(p.getZ() + Math.sin(ang) * 16);
            int y = l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (Math.abs(y - p.getY()) > 8) continue;
            vigiar(p, s, new Vec3(x + .5, y, z + .5), 20 * 12);
            return;
        }
    }

    static void vigiar(ServerPlayer p, Estado s, Vec3 onde, int duracao) {
        s.ele = Mod_.VISITANTE.get().create(p.serverLevel());
        s.ele.modo(Visitante.ESPIANDO);
        s.ele.setPos(onde.x, onde.y, onde.z);
        olhar(s.ele, p);
        p.serverLevel().addFreshEntity(s.ele);
        s.vigia = duracao;
        s.olhado = 0;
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
            v.modo(Visitante.FELIZ);
            tocar(p, Mod_.ALEGRIA.get());
            legenda(p, "Obrigado! :D");
        }
    }

    static void assustar(ServerPlayer p, Estado s) {
        s.missao = false;
        s.morte = 45;
        Mod_.REDE.send(PacketDistributor.PLAYER.with(() -> p), new Mod_.Susto());
        p.playNotifySound(Mod_.RISADA.get(), SoundSource.MASTER, 1f, 1f);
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
        d.putLong("relogio", d.getInt("feitas") * 24000L);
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
                    d.putLong("relogio", 3 * 24000L);
                    return 1;
                }))
                .then(Commands.literal("espiar").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    Estado s = ESTADOS.computeIfAbsent(p.getUUID(), k -> new Estado());
                    if (s.missao || s.saida > 0 || s.morte > 0) return 0;
                    sumir(s);
                    if (!espiarJanela(p, s)) observarDeLonge(p, s);
                    s.pausa = 20 * 60;
                    return 1;
                }))
                .then(Commands.literal("dia").then(Commands.argument("n",
                        com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 30)).executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    int n = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "n");
                    limpar(p);
                    CompoundTag d = dados(p);
                    d.putBoolean("fim", false);
                    d.putInt("feitas", Math.min(PEDIDOS.length, n - 1));
                    d.putLong("relogio", (n - 1) * 24000L);
                    return 1;
                })))
                .then(Commands.literal("lar").executes(c -> {
                    Lar.construir(c.getSource().getPlayerOrException(), 20);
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
