package com.exemplo.visitante;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;

/** Carrega e desenha os modelos em assets/visitante/m/. */
class Malha {
    static final Map<String, Map<Integer, List<float[]>>> CACHE = new HashMap<>();

    static Map<Integer, List<float[]>> ler(String nome) {
        return CACHE.computeIfAbsent(nome, n -> {
            Map<Integer, List<float[]>> m = new HashMap<>();
            try (var r = Minecraft.getInstance().getResourceManager().openAsReader(Mod_.rl("m/" + n + ".txt"))) {
                r.lines().forEach(linha -> {
                    String[] p = linha.split(" ");
                    float[] f = new float[p.length];
                    for (int i = 0; i < p.length; i++) f[i] = Float.parseFloat(p[i]);
                    m.computeIfAbsent((int) f[0], k -> new ArrayList<>()).add(f);
                });
            } catch (Exception ex) {
                throw new RuntimeException(ex);
            }
            return m;
        });
    }

    static void desenhar(String nome, PoseStack pose, MultiBufferSource buf, int luz) {
        var m = pose.last().pose();
        var n = pose.last().normal();
        ler(nome).forEach((tex, tris) -> {
            VertexConsumer vc = buf.getBuffer(RenderType.entityCutoutNoCull(Mod_.rl("textures/m/" + nome + "_" + tex + ".png")));
            for (float[] f : tris) {
                for (int k : new int[]{0, 1, 2, 2}) {
                    int i = 4 + k * 5;
                    vc.vertex(m, f[i], f[i + 1], f[i + 2]).color((int) f[1], (int) f[2], (int) f[3], 255)
                            .uv(f[i + 3], f[i + 4]).overlayCoords(OverlayTexture.NO_OVERLAY)
                            .uv2(luz).normal(n, 0, 1, 0).endVertex();
                }
            }
        });
    }

    /** Imagem deitada no chao. */
    static void deitada(String textura, float largura, float comprimento, float y, PoseStack pose, MultiBufferSource buf, int luz) {
        var m = pose.last().pose();
        var n = pose.last().normal();
        VertexConsumer vc = buf.getBuffer(RenderType.entityCutoutNoCull(Mod_.rl(textura)));
        float x = largura / 2, z = comprimento / 2;
        float[][] c = {{-x, -z, 0, 0}, {-x, z, 0, 1}, {x, z, 1, 1}, {x, -z, 1, 0}};
        for (float[] q : c) {
            vc.vertex(m, q[0], y, q[1]).color(255, 255, 255, 255).uv(q[2], q[3]).overlayCoords(OverlayTexture.NO_OVERLAY)
                    .uv2(luz).normal(n, 0, 1, 0).endVertex();
        }
    }
}
