package com.exemplo.visitante;

import java.io.BufferedReader;
import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = Mod_.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public class Cliente {
    static long sustoAte, tremerAte;
    static boolean tremendo, eraTelaCheia, temPos;
    static final int[] posX = new int[1], posY = new int[1], larg = new int[1], alt = new int[1];
    static int espera;
    static double fase;
    static long inicioTremor;

    /** 0 quando começam os 10 segundos, 1 no fim. */
    static float forca() { return Math.min(1f, (System.currentTimeMillis() - inicioTremor) / 10000f); }

    static void tremer() { tremerAte = System.currentTimeMillis() + 600; }

    @Mod.EventBusSubscriber(modid = Mod_.ID, value = Dist.CLIENT)
    public static class Tremor {
        @SubscribeEvent
        public static void tick(net.minecraftforge.event.TickEvent.ClientTickEvent e) {
            if (e.phase != net.minecraftforge.event.TickEvent.Phase.END) return;
            var janela = Minecraft.getInstance().getWindow();
            long id = janela.getWindow();
            boolean ativo = System.currentTimeMillis() < Math.max(tremerAte, tremerAte == 0 ? 0 : sustoAte);
            if (ativo && !tremendo) {                 // começou: sai da tela cheia
                tremendo = true;
                temPos = false;
                espera = 0;
                inicioTremor = System.currentTimeMillis();
                eraTelaCheia = janela.isFullscreen();
                if (eraTelaCheia) janela.toggleFullScreen();
            } else if (ativo) {
                if (janela.isFullscreen() || ++espera < 4) return;
                var tela = GLFW.glfwGetVideoMode(GLFW.glfwGetPrimaryMonitor());
                if (tela == null) return;
                if (!temPos) {                        // guarda lugar e tamanho, e encolhe
                    GLFW.glfwRestoreWindow(id);
                    GLFW.glfwGetWindowPos(id, posX, posY);
                    GLFW.glfwGetWindowSize(id, larg, alt);
                    GLFW.glfwSetWindowSize(id, tela.width() * 6 / 10, tela.height() * 6 / 10);
                    temPos = true;
                }
                // vai de um lado ao outro, passando pelos cantos
                fase += .35 + .45 * forca();
                int livreX = tela.width() * 4 / 10, livreY = Math.max(0, tela.height() * 4 / 10 - 80);
                int x = (int) ((Math.sin(fase) + 1) / 2 * livreX + Math.random() * 24 - 12);
                int y = 40 + (int) ((Math.sin(fase * .61) + 1) / 2 * livreY + Math.random() * 24 - 12);
                GLFW.glfwSetWindowPos(id, x, y);
            } else if (tremendo) {                    // acabou: volta como estava
                tremendo = false;
                tremerAte = 0;
                if (temPos) {
                    GLFW.glfwSetWindowSize(id, larg[0], alt[0]);
                    GLFW.glfwSetWindowPos(id, posX[0], posY[0]);
                }
                if (eraTelaCheia && !janela.isFullscreen()) janela.toggleFullScreen();
            }
        }

        @SubscribeEvent
        public static void camera(net.minecraftforge.client.event.ViewportEvent.ComputeCameraAngles e) {
            if (!tremendo) return;
            e.setYaw(e.getYaw() + (float) (Math.random() - .5) * 2f);
            e.setPitch(e.getPitch() + (float) (Math.random() - .5) * 2f);
            e.setRoll(e.getRoll() + (float) (Math.random() - .5) * 4f);
        }
    }

    static void mostrarSusto() { sustoAte = System.currentTimeMillis() + 2500; }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(Mod_.VISITANTE.get(), Desenho::new);
    }

    @SubscribeEvent
    public static void overlays(RegisterGuiOverlaysEvent e) {
        e.registerAboveAll("sangue", (gui, g, partial, w, h) -> {
            if (!tremendo) return;
            float pulso = (float) Math.abs(Math.sin(System.currentTimeMillis() / 180.0));
            int alfa = (int) (50 + 110 * forca() + 30 * pulso);
            g.fill(0, 0, w, h, (alfa << 24) | 0x8A0303);
            // bordas mais escuras
            int borda = (int) (h * (.12f + .18f * forca()));
            g.fillGradient(0, 0, w, borda, 0xE0400000, 0x00400000);
            g.fillGradient(0, h - borda, w, h, 0x00400000, 0xE0400000);
        });
        e.registerAboveAll("susto", (gui, g, partial, w, h) -> {
            if (System.currentTimeMillis() > sustoAte) return;
            int tremor = (int) (Math.random() * 12) - 6;
            g.blit(Mod_.rl("textures/susto.png"), tremor - 8, -tremor - 8, w + 16, h + 16, 0, 0, 498, 284, 498, 284);
        });
    }

    static class Desenho extends EntityRenderer<Visitante> {
        static final ResourceLocation[] TEX = {
                Mod_.rl("textures/branco.png"), Mod_.rl("textures/olhos.png"), Mod_.rl("textures/boca.png")};
        final List<List<float[]>> tris = List.of(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());

        Desenho(EntityRendererProvider.Context ctx) {
            super(ctx);
            try (BufferedReader r = Minecraft.getInstance().getResourceManager().openAsReader(Mod_.rl("modelo.txt"))) {
                r.lines().forEach(linha -> {
                    String[] p = linha.split(" ");
                    float[] f = new float[p.length];
                    for (int i = 0; i < p.length; i++) f[i] = Float.parseFloat(p[i]);
                    tris.get((int) f[0]).add(f);
                });
            } catch (Exception ex) {
                throw new RuntimeException(ex);
            }
        }

        @Override
        public void render(Visitante v, float yaw, float partial, PoseStack pose, MultiBufferSource buf, int luz) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(-yaw));
            animar(v, v.tickCount + partial, pose);
            var m = pose.last().pose();
            var n = pose.last().normal();
            if (v.modo() == Visitante.PEDINDO || v.modo() == Visitante.ESPIANDO) {   // parado
                VertexConsumer q = buf.getBuffer(RenderType.entityCutoutNoCull(Mod_.rl("textures/parado.png")));
                float meia = 0.8228f;
                float[][] cantos = {{-meia, 0, 0, 1}, {meia, 0, 1, 1}, {meia, 2.2f, 1, 0}, {-meia, 2.2f, 0, 0}};
                for (float[] c : cantos) {
                    q.vertex(m, c[0], c[1], 0).color(255, 255, 255, 255).uv(c[2], c[3])
                            .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
                            .normal(n, 0, 1, 0).endVertex();
                }
                pose.popPose();
                super.render(v, yaw, partial, pose, buf, luz);
                return;
            }
            for (int t = 0; t < 3; t++) {
                VertexConsumer vc = buf.getBuffer(RenderType.entityCutoutNoCull(TEX[t]));
                for (float[] f : tris.get(t)) {
                    // o jogo desenha quads: repete o último vértice do triângulo
                    for (int k : new int[]{0, 1, 2, 2}) {
                        int i = 4 + k * 5;
                        vc.vertex(m, f[i], f[i + 1], f[i + 2]).color((int) f[1], (int) f[2], (int) f[3], 255)
                                .uv(f[i + 3], f[i + 4]).overlayCoords(OverlayTexture.NO_OVERLAY)
                                .uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
                    }
                }
            }
            pose.popPose();
            super.render(v, yaw, partial, pose, buf, luz);
        }

        /** Movimentos do corpo inteiro, um para cada modo. */
        private void animar(Visitante v, float t, PoseStack pose) {
            float cresce = Math.min(1f, t / 10f);          // surge crescendo
            float respira = (float) Math.sin(t * .12) * .025f;
            switch (v.modo()) {
                case Visitante.PERSEGUINDO -> {
                    pose.translate(Math.sin(t * 2.3) * .04, Math.abs(Math.sin(t * .5)) * .25, 0);
                    pose.mulPose(Axis.XP.rotationDegrees(22));
                    pose.mulPose(Axis.ZP.rotationDegrees((float) Math.sin(t * .5) * 9));
                }
                case Visitante.ESPIANDO -> {
                    // inclina devagar para o lado, com um tremor de vez em quando
                    pose.translate(t % 90 < 6 ? Math.sin(t * 3) * .05 : 0, 0, 0);
                    pose.mulPose(Axis.ZP.rotationDegrees((float) Math.sin(t * .04) * 14));
                    pose.mulPose(Axis.XP.rotationDegrees(7));
                }
                case Visitante.FELIZ -> {
                    pose.translate(0, Math.abs(Math.sin(t * .35)) * .5, 0);
                    pose.mulPose(Axis.YP.rotationDegrees(t * 18));
                }
                default -> {
                    pose.translate(0, .1 + Math.sin(t * .1) * .08, 0);
                    pose.mulPose(Axis.ZP.rotationDegrees((float) Math.sin(t * .07) * 4));
                }
            }
            pose.scale(cresce * (1 - respira), cresce * (1 + respira), cresce * (1 - respira));
        }

        @Override
        public ResourceLocation getTextureLocation(Visitante v) { return TEX[0]; }
    }
}
