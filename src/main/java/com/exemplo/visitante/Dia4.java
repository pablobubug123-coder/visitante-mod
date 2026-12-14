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
    static Caca caca;

    static void receber(int f) {
        if (f == 4 && fase != 4) inicioCaca = System.currentTimeMillis();
        fase = f;
        ate = System.currentTimeMillis() + 1200;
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
            boolean agora = fase > 0;
            if (agora != vermelho) {                 // repinta a grama
                vermelho = agora;
                if (mc.level != null) mc.levelRenderer.allChanged();
            }
            if (fase > 0) mc.getMusicManager().stopPlaying();
            var sons = mc.getSoundManager();
            if (fase > 0 && fase < 4) {
                if (musica == null) {
                    musica = SimpleSoundInstance.forUI(Mod_.MUSICA.get(), 1f, 1f);
                    sons.play(musica);
                }
            } else if (musica != null) {
                sons.stop(musica);
                musica = null;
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
            if (!vermelho) return;
            e.setRed(.45f);
            e.setGreen(.02f);
            e.setBlue(.02f);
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
                if (vermelho) return 0x8A0303;
                return mundo != null && pos != null ? BiomeColors.getAverageGrassColor(mundo, pos)
                        : GrassColor.getDefaultColor();
            }, Blocks.GRASS_BLOCK, Blocks.GRASS, Blocks.TALL_GRASS, Blocks.FERN, Blocks.LARGE_FERN);
        }

        @SubscribeEvent
        public static void telas(RegisterGuiOverlaysEvent e) {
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
