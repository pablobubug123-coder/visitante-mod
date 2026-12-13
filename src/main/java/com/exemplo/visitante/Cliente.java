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

@Mod.EventBusSubscriber(modid = Mod_.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public class Cliente {
    static long sustoAte, tremerAte;
    static boolean tremendo, eraTelaCheia, temPos;
    static final int[] posX = new int[1], posY = new int[1];

    static void tremer() { tremerAte = System.currentTimeMillis() + 600; }

    @Mod.EventBusSubscriber(modid = Mod_.ID, value = Dist.CLIENT)
    public static class Tremor {
        @SubscribeEvent
        public static void tick(net.minecraftforge.event.TickEvent.ClientTickEvent e) {
            if (e.phase != net.minecraftforge.event.TickEvent.Phase.END) return;
            var janela = Minecraft.getInstance().getWindow();
            boolean ativo = System.currentTimeMillis() < Math.max(tremerAte, tremerAte == 0 ? 0 : sustoAte);
            if (ativo && !tremendo) {                 // começou: sai da tela cheia
                tremendo = true;
                temPos = false;
                eraTelaCheia = janela.isFullscreen();
                if (eraTelaCheia) janela.toggleFullScreen();
            } else if (ativo && !janela.isFullscreen()) {
                long id = janela.getWindow();
                if (!temPos) {                        // guarda o lugar da janela
                    org.lwjgl.glfw.GLFW.glfwGetWindowPos(id, posX, posY);
                    temPos = true;
                }
                org.lwjgl.glfw.GLFW.glfwSetWindowPos(id, posX[0] + (int) (Math.random() * 30) - 15,
                        posY[0] + (int) (Math.random() * 30) - 15);
            } else if (!ativo && tremendo) {          // acabou: volta como estava
                tremendo = false;
                tremerAte = 0;
                if (temPos) org.lwjgl.glfw.GLFW.glfwSetWindowPos(janela.getWindow(), posX[0], posY[0]);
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
