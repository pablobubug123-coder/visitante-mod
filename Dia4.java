package com.exemplo.visitante;

import com.mojang.blaze3d.systems.RenderSystem;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.GrassColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Efeitos do dia 4 no cliente: mundo vermelho, musica, lembranca e cacada. */
public class Dia4 {
    static int fase;
    static long ate, inicioCaca;
    static boolean vermelho;
    static SoundInstance musica;
    static int tocando;
    static int nivel, nivelPintado;
    static long nivelAte;

    /** De 0 (normal) a 1 (tudo vermelho). */
    static float corrupcao() {
        if (fase > 0) return 1f;
        return Math.min(1f, nivel / 4f);
    }

    static int mistura(int cor) {
        float k = corrupcao();
        int r = (int) (((cor >> 16) & 255) * (1 - k) + 0x8A * k);
        int gr = (int) (((cor >> 8) & 255) * (1 - k) + 3 * k);
        int b = (int) ((cor & 255) * (1 - k) + 3 * k);
        return (r << 16) | (gr << 8) | b;
    }
    static Caca caca;

    static void receber(int f) {
        if (f >= 10) {
            nivel = f - 10;
            nivelAte = System.currentTimeMillis() + 2000;
            return;
        }
        if (f == 6) {
            Minecraft.getInstance().setScreen(new Deus());
            return;
        }
        if (f == 5) {
            Sistema.escutar();
            return;
        }
        if (f == 4 && fase != 4) inicioCaca = System.currentTimeMillis();
        fase = f;
        ate = System.currentTimeMillis() + 1200;
    }

    /** "I AM GOD" por 3 segundos; depois o jogo salva e fecha. */
    static class Deus extends net.minecraft.client.gui.screens.Screen {
        int t;

        Deus() { super(Component.empty()); }

        @Override
        public void tick() {
            if (t == 0) minecraft.getSoundManager().play(SimpleSoundInstance.forUI(Mod_.RISADA.get(), .6f, 1f));
            if (++t == 60) {
                Sistema.trocarParede();
                minecraft.stop();
            }
        }

        @Override
        public void render(net.minecraft.client.gui.GuiGraphics g, int mx, int my, float pt) {
            g.fill(0, 0, width, height, 0xFF000000);
            g.pose().pushPose();
            g.pose().translate(width / 2f + Math.random() * 8 - 4, height / 2f + Math.random() * 8 - 4, 0);
            g.pose().scale(5, 5, 1);
            g.drawCenteredString(font, "I AM GOD", 0, -4, 0xD00000);
            g.pose().popPose();
        }

        @Override public boolean shouldCloseOnEsc() { return false; }
        @Override public boolean isPauseScreen() { return false; }
    }

    /** Bichinhos espalhados em volta do jogador enquanto dura o dia 4. */
    static final java.util.List<double[]> BICHOS = new java.util.ArrayList<>();
    static final int[][] FOGO = {{302, 171},{91, 127},{88, 129},{98, 144},{78, 119},{69, 142},{127, 155},{56, 124},{42, 92},{208, 102}};
    static final java.util.List<double[]> FOGOS = new java.util.ArrayList<>();
    static final int[][] TAM = {{82, 115},{43, 79},{47, 47},{43, 43},{61, 93},{122, 75},{93, 65},{186, 65},{108, 93},{90, 65},{94, 39},{132, 107},{54, 36},{65, 133},{133, 89},{61, 47}};

    static void espalhar() {
        var mc = Minecraft.getInstance();
        var r = new java.util.Random();
        BICHOS.clear();
        for (int i = 0; i < 40; i++) {
            double x = mc.player.getX() + r.nextInt(41) - 20, z = mc.player.getZ() + r.nextInt(41) - 20;
            int y = mc.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    (int) Math.floor(x), (int) Math.floor(z));
            BICHOS.add(new double[]{x, y, z, i % TAM.length});
        }
    }

    static double andado, ultimoX, ultimoZ;

    /** Do dia 4 em diante, cada passo no chao faz esse som. */
    static void passos(Minecraft mc) {
        var p = mc.player;
        if (p == null || nivel < 3) { andado = 0; return; }
        double dx = p.getX() - ultimoX, dz = p.getZ() - ultimoZ;
        ultimoX = p.getX();
        ultimoZ = p.getZ();
        if (!p.onGround() || p.isPassenger() || Math.abs(dx) > 4 || Math.abs(dz) > 4) return;
        andado += Math.sqrt(dx * dx + dz * dz);
        if (andado >= (p.isSprinting() ? 1.6 : 2.2)) {
            andado = 0;
            mc.getSoundManager().play(SimpleSoundInstance.forUI(Mod_.PASSOS.get(), .85f + SORTEIO.nextFloat() * .3f, .8f));
        }
    }

    static final java.util.Random SORTEIO = new java.util.Random();

    /** Dia 5 em diante: mantem 24 chamas espalhadas perto do jogador. */
    static void manterFogos(Minecraft mc) {
        if (nivel < 4 || mc.player == null || mc.level == null) {
            FOGOS.clear();
            return;
        }
        FOGOS.removeIf(f -> mc.player.distanceToSqr(f[0], f[1], f[2]) > 45 * 45);
        if (FOGOS.size() < 24 && mc.player.tickCount % 3 == 0) {
            double x = mc.player.getX() + SORTEIO.nextInt(61) - 30, z = mc.player.getZ() + SORTEIO.nextInt(61) - 30;
            int y = mc.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    (int) Math.floor(x), (int) Math.floor(z));
            FOGOS.add(new double[]{x, y, z, SORTEIO.nextInt(FOGO.length), 1.2 + SORTEIO.nextDouble() * 1.8});
        }
    }

    /** Dia 4 em diante: 30 bichinhos mortos espalhados perto do jogador. */
    static void manterBichos(Minecraft mc) {
        if ((nivel < 3 && !vermelho) || mc.player == null || mc.level == null) {
            BICHOS.clear();
            return;
        }
        BICHOS.removeIf(b -> mc.player.distanceToSqr(b[0], b[1], b[2]) > 45 * 45);
        if (BICHOS.size() < 30 && mc.player.tickCount % 3 == 1) {
            double x = mc.player.getX() + SORTEIO.nextInt(57) - 28, z = mc.player.getZ() + SORTEIO.nextInt(57) - 28;
            int y = mc.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    (int) Math.floor(x), (int) Math.floor(z));
            BICHOS.add(new double[]{x, y, z, SORTEIO.nextInt(TAM.length)});
        }
    }

    static void desenharFogos(RenderLevelStageEvent e) {
        var cam = e.getCamera().getPosition();
        var buf = Minecraft.getInstance().renderBuffers().bufferSource();
        var pose = e.getPoseStack();
        long ms = System.currentTimeMillis();
        for (double[] f : FOGOS) {
            int k = (int) ((f[3] + ms / 140) % FOGO.length);
            float alt = (float) f[4], meia = alt * FOGO[k][0] / FOGO[k][1] / 2;
            pose.pushPose();
            pose.translate(f[0] - cam.x, f[1] - cam.y, f[2] - cam.z);
            pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-e.getCamera().getYRot() + 180));
            var m = pose.last().pose();
            var n = pose.last().normal();
            var tipo = net.minecraft.client.renderer.RenderType.entityCutoutNoCull(Mod_.rl("textures/fogo/" + k + ".png"));
            var vc = buf.getBuffer(tipo);
            float[][] c = {{-meia, 0, 0, 1}, {meia, 0, 1, 1}, {meia, alt, 1, 0}, {-meia, alt, 0, 0}};
            for (float[] q : c)
                vc.vertex(m, q[0], q[1], 0).color(255, 255, 255, 255).uv(q[2], q[3])
                        .overlayCoords(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY)
                        .uv2(net.minecraft.client.renderer.LightTexture.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
            buf.endBatch(tipo);
            pose.popPose();
        }
    }

    static void desenharBichos(RenderLevelStageEvent e) {
        var mc = Minecraft.getInstance();
        var cam = e.getCamera().getPosition();
        var buf = mc.renderBuffers().bufferSource();
        var pose = e.getPoseStack();
        for (double[] b : BICHOS) {
            int k = (int) b[3];
            float alt = Math.min(1.4f, TAM[k][1] / 80f), meia = alt * TAM[k][0] / TAM[k][1] / 2;
            pose.pushPose();
            pose.translate(b[0] - cam.x, b[1] - cam.y, b[2] - cam.z);
            pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-e.getCamera().getYRot() + 180));
            var m = pose.last().pose();
            var n = pose.last().normal();
            var tipo = net.minecraft.client.renderer.RenderType.entityCutoutNoCull(Mod_.rl("textures/b/" + k + ".png"));
            var vc = buf.getBuffer(tipo);
            float[][] c = {{-meia, 0, 0, 1}, {meia, 0, 1, 1}, {meia, alt, 1, 0}, {-meia, alt, 0, 0}};
            for (float[] q : c) {
                vc.vertex(m, q[0], q[1], 0).color(255, 255, 255, 255).uv(q[2], q[3])
                        .overlayCoords(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY)
                        .uv2(net.minecraft.client.renderer.LightTexture.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
            }
            buf.endBatch(tipo);
            pose.popPose();
        }
    }

    /** Audio em repeticao que comeca lento e acelera. */
    static class Caca extends AbstractTickableSoundInstance {
        Caca() {
            super(Mod_.CACA.get(), SoundSource.MASTER, SoundInstance.createUnseededRandom());
            looping = true;
            relative = true;
            attenuation = SoundInstance.Attenuation.NONE;
            pitch = .6f;
        }

        @Override
        public void tick() {
            if (fase != 4) stop();
            pitch = .6f + 1.2f * Math.min(1f, (System.currentTimeMillis() - inicioCaca) / 90000f);
        }
    }

    @Mod.EventBusSubscriber(modid = Mod_.ID, value = Dist.CLIENT)
    public static class Jogando {
        @SubscribeEvent
        public static void tick(TickEvent.ClientTickEvent e) {
            if (e.phase != TickEvent.Phase.END) return;
            var mc = Minecraft.getInstance();
            if (mc.level == null || System.currentTimeMillis() > ate) fase = 0;
            if (mc.isPaused()) nivelAte = System.currentTimeMillis() + 2000;
            if (mc.level == null || System.currentTimeMillis() > nivelAte) nivel = 0;
            boolean agora = fase > 0;
            manterFogos(mc);
            manterBichos(mc);
            passos(mc);
            if (nivel != nivelPintado) {             // o dia mudou: repinta o mundo
                nivelPintado = nivel;
                if (mc.level != null) mc.levelRenderer.allChanged();
            }
            if (mc.player != null && System.currentTimeMillis() < Sistema.ouvirAte && mc.player.tickCount % 5 == 0)
                Mod_.REDE.sendToServer(new Mod_.Voz(Sistema.nivel));
            if (agora != vermelho) {                 // repinta a grama
                vermelho = agora;
                if (mc.level != null) mc.levelRenderer.allChanged();
            }
            int quer = nivel >= 4 ? 5 : (fase > 0 || nivel >= 3) ? 4 : 0;     // 4 = dia 4, 5 = dia 5 em diante
            if (quer > 0) mc.getMusicManager().stopPlaying();
            var sons = mc.getSoundManager();
            if (quer != tocando) {
                if (musica != null) sons.stop(musica);
                musica = null;
                tocando = quer;
            }
            if (quer > 0 && musica == null) {
                var som = quer == 5 ? Mod_.MUSICA5.get() : Mod_.MUSICA.get();
                musica = new SimpleSoundInstance(som.getLocation(), SoundSource.MASTER, .8f, 1f,
                        SoundInstance.createUnseededRandom(), true, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true);
                sons.play(musica);
            }
            if (fase == 4) {
                if (caca == null) {
                    caca = new Caca();
                    sons.play(caca);
                }
            } else if (caca != null) {
                sons.stop(caca);
                caca = null;
            }
        }

        @SubscribeEvent
        public static void corNeblina(ViewportEvent.ComputeFogColor e) {
            float k = corrupcao();
            if (k <= 0) return;
            e.setRed(e.getRed() * (1 - k) + .5f * k);
            e.setGreen(e.getGreen() * (1 - k));
            e.setBlue(e.getBlue() * (1 - k));
        }

        @SubscribeEvent
        public static void neblina(ViewportEvent.RenderFog e) {
            if (!vermelho) return;
            e.setNearPlaneDistance(2f);
            e.setFarPlaneDistance(40f);
            e.setCanceled(true);
        }

        @SubscribeEvent
        public static void ceu(RenderLevelStageEvent e) {
            if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
                if (vermelho || nivel >= 3) desenharBichos(e);
                if (nivel >= 4) desenharFogos(e);
            }
            if (!vermelho || e.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY) return;
            RenderSystem.clearColor(.45f, .02f, .02f, 1f);
            RenderSystem.clear(16384, Minecraft.ON_OSX);     // 16384 = buffer de cor
        }
    }

    @Mod.EventBusSubscriber(modid = Mod_.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static class Registro {
        @SubscribeEvent
        public static void grama(RegisterColorHandlersEvent.Block e) {
            e.register((estado, mundo, pos, i) -> {
                return mistura(mundo != null && pos != null ? BiomeColors.getAverageGrassColor(mundo, pos)
                        : GrassColor.getDefaultColor());
            }, Blocks.GRASS_BLOCK, Blocks.GRASS, Blocks.TALL_GRASS, Blocks.FERN, Blocks.LARGE_FERN);
            e.register((estado, mundo, pos, i) -> mistura(mundo != null && pos != null
                            ? BiomeColors.getAverageFoliageColor(mundo, pos) : 0x48B518),
                    Blocks.OAK_LEAVES, Blocks.JUNGLE_LEAVES, Blocks.ACACIA_LEAVES, Blocks.DARK_OAK_LEAVES, Blocks.VINE);
        }

        @SubscribeEvent
        public static void telas(RegisterGuiOverlaysEvent e) {
            e.registerBelowAll("corrupcao", (gui, g, partial, w, h) -> {
                float k = corrupcao();
                if (k <= 0) return;
                int alfa = (int) (25 * k + (fase > 0 ? 75 : 0) + Math.max(0, nivel - 3) * 8);
                g.fill(0, 0, w, h, (Math.min(150, alfa) << 24) | 0x990000);
            });
            e.registerAboveAll("fogo", (gui, g, partial, w, h) -> {
                if (!vermelho) return;                       // fogo do dia 4
                int quadro = (int) (System.currentTimeMillis() / 70 % 20), alto = h / 2;
                com.mojang.blaze3d.systems.RenderSystem.enableBlend();
                g.blit(Mod_.rl("textures/fogo_tela.png"), 0, h - alto, w, alto, 0, quadro * 183, 245, 183, 245, 3660);
            });
            e.registerAboveAll("clarao", (gui, g, partial, w, h) -> {
                long passou = System.currentTimeMillis() - inicioCaca;
                if (fase == 4 && passou < 3000 && passou / 150 % 3 == 0) g.fill(0, 0, w, h, 0x70FF0000);
            });
            e.registerAboveAll("lembranca", (gui, g, partial, w, h) -> {
                if (fase != 2 && fase != 3) return;
                g.fill(0, 0, w, h, 0xFF000000);
                var fonte = Minecraft.getInstance().font;
                if (fase == 2) {
                    int lado = (int) (h * .72f);
                    g.blit(Mod_.rl("textures/memoria.png"), (w - lado) / 2, (int) (h * .06f), lado, lado,
                            0, 0, 500, 500, 500, 500);
                    g.drawCenteredString(fonte, Component.literal("ELE SOFREU, AGORA É VOCÊ"), w / 2,
                            (int) (h * .84f), 0xFF3030);
                } else {
                    g.pose().pushPose();
                    g.pose().translate(w / 2f + Math.random() * 6 - 3, h / 2f + Math.random() * 6 - 3, 0);
                    g.pose().scale(7, 7, 1);
                    g.drawCenteredString(fonte, "MORRA", 0, -4, 0xB00000);
                    g.pose().popPose();
                }
            });
        }
    }
}
