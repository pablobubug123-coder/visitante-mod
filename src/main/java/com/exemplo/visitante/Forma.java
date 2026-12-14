package com.exemplo.visitante;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;

/** Desenha a forma do dia 4 (forma.txt). */
class Forma {
    static final int TEXTURAS = 14;
    static List<List<float[]>> tris;

    static void carregar() {
        tris = new ArrayList<>();
        for (int i = 0; i < TEXTURAS; i++) tris.add(new ArrayList<>());
        try (var r = Minecraft.getInstance().getResourceManager().openAsReader(Mod_.rl("forma.txt"))) {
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

    static void desenhar(org.joml.Matrix4f m, org.joml.Matrix3f n, MultiBufferSource buf) {
        if (tris == null) carregar();
        for (int t = 0; t < TEXTURAS; t++) {
            VertexConsumer vc = buf.getBuffer(RenderType.entityCutoutNoCull(Mod_.rl("textures/f/" + t + ".png")));
            for (float[] f : tris.get(t)) {
                for (int k : new int[]{0, 1, 2, 2}) {
                    int i = 4 + k * 5;
                    vc.vertex(m, f[i], f[i + 1], f[i + 2]).color((int) f[1], (int) f[2], (int) f[3], 255)
                            .uv(f[i + 3], f[i + 4]).overlayCoords(OverlayTexture.NO_OVERLAY)
                            .uv2(LightTexture.FULL_BRIGHT).normal(n, 0, 1, 0).endVertex();
                }
            }
        }
    }
}
