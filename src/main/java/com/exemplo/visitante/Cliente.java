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
    static long sustoAte;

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

        @Override
        public ResourceLocation getTextureLocation(Visitante v) { return TEX[0]; }
    }
}
