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
    static final String[] ERROS = {"Falha ao carregar o mundo", "ELE esta aqui", "player.exe parou",
            "Memoria corrompida", "Nao ha como sair", "Voce disse SIM", "Erro 666: corra", "Arquivo nao encontrado"};
    static net.minecraft.client.resources.sounds.SoundInstance risadaPanico;
    static boolean perguntar;

    static void somDoPanico() {
        var sons = Minecraft.getInstance().getSoundManager();
        boolean toca = tremendo && System.currentTimeMillis() >= sustoAte && System.currentTimeMillis() < tremerAte;
        if (toca && (risadaPanico == null || !sons.isActive(risadaPanico))) {
            risadaPanico = net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(Mod_.PANICO.get(), 1f, 1f);
            sons.play(risadaPanico);
        } else if (!toca && risadaPanico != null) {
            sons.stop(risadaPanico);
            risadaPanico = null;
        }
    }

    /** Pergunta clara, fora do clima de terror. Padrao: tudo desligado. */
    static class Permissao extends net.minecraft.client.gui.screens.Screen {
        Permissao() { super(net.minecraft.network.chat.Component.empty()); }

        private void botao(int y, java.util.function.Supplier<String> texto, Runnable acao) {
            addRenderableWidget(net.minecraft.client.gui.components.Button.builder(
                    net.minecraft.network.chat.Component.literal(texto.get()), b -> {
                        acao.run();
                        b.setMessage(net.minecraft.network.chat.Component.literal(texto.get()));
                    }).bounds(width / 2 - 140, y, 280, 20).build());
        }

        @Override
        protected void init() {
            botao(height / 2 - 30, () -> "Microfone (mede so o volume): " + (Sistema.mic ? "SIM" : "NAO"),
                    () -> Sistema.mic = !Sistema.mic);
            botao(height / 2 - 5, () -> "Trocar papel de parede por 30s: " + (Sistema.parede ? "SIM" : "NAO"),
                    () -> Sistema.parede = !Sistema.parede);
            botao(height / 2 + 30, () -> "Continuar", () -> {
                Sistema.salvar();
                onClose();
            });
        }

        @Override
        public void render(net.minecraft.client.gui.GuiGraphics g, int mx, int my, float pt) {
            renderBackground(g);
            g.drawCenteredString(font, "O mod Visitante pede sua permissao", width / 2, height / 2 - 70, 0xFFFFFF);
            g.drawCenteredString(font, "Nada e gravado. No dia 4, o jogo tambem FECHA sozinho.", width / 2,
                    height / 2 - 55, 0xFFAAAA);
            super.render(g, mx, my, pt);
            if (Sistema.mic) {                        // teste ao vivo: fale e veja a barra
                Sistema.escutar();
                g.drawCenteredString(font, "Fale agora. Volume: " + Sistema.nivel, width / 2, height / 2 + 58, 0xFFFFFF);
                g.fill(width / 2 - 100, height / 2 + 72, width / 2 + 100, height / 2 + 80, 0xFF333333);
                g.fill(width / 2 - 100, height / 2 + 72, width / 2 - 100 + Sistema.nivel * 2, height / 2 + 80, 0xFF33CC33);
            }
        }
    }

    /** Tela que aparece ao entrar no mundo. O NO foge; so resta o YES. */
    static class Pergunta extends net.minecraft.client.gui.screens.Screen {
        Pergunta() { super(net.minecraft.network.chat.Component.empty()); }

        @Override
        protected void init() {
            var sim = net.minecraft.client.gui.components.Button.builder(
                    net.minecraft.network.chat.Component.literal("YES"), b -> {
                        minecraft.getSoundManager().play(
                                net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(Mod_.SIM.get(), 1f, 1f));
                        onClose();
                    }).bounds(width / 2 - 90, height - 40, 70, 20).build();
            var nao = net.minecraft.client.gui.components.Button.builder(
                    net.minecraft.network.chat.Component.literal("NO"), b -> {
                        b.setX((int) (Math.random() * (width - 70)));
                        b.setY((int) (Math.random() * (height - 20)));
                        b.setFocused(false);
                        setFocused(null);
                    }).bounds(width / 2 + 20, height - 40, 70, 20).build();
            addRenderableWidget(net.minecraft.client.gui.components.Button.builder(
                    net.minecraft.network.chat.Component.literal("Permissoes"), b -> {
                        perguntar = true;
                        Sistema.decidido = false;
                        minecraft.setScreen(new Permissao());
                    }).bounds(5, 5, 90, 20).build());
            addRenderableWidget(sim);
            addRenderableWidget(nao);
        }

        @Override
        public void render(net.minecraft.client.gui.GuiGraphics g, int mx, int my, float pt) {
            g.fill(0, 0, width, height, 0xFF060303);
            float esc = Math.min(width / 960f, height / 672f);
            int w = (int) (960 * esc), h = (int) (672 * esc);
            g.blit(Mod_.rl("textures/pergunta.png"), (width - w) / 2, (height - h) / 2, w, h, 0, 0, 960, 672, 960, 672);
            super.render(g, mx, my, pt);
        }

        @Override public boolean shouldCloseOnEsc() { return false; }
    }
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
            var mc = Minecraft.getInstance();
            if (perguntar && mc.player != null && mc.screen == null) {
                Sistema.carregar();
                if (!Sistema.decidido) {
                    mc.setScreen(new Permissao());
                } else {
                    perguntar = false;
                    mc.setScreen(new Pergunta());
                }
            }
            somDoPanico();
            var janela = mc.getWindow();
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
        public static void entrou(net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingIn e) {
            perguntar = true;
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
        e.registerEntityRenderer(Mod_.CORPO.get(), DesenhoCorpo::new);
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
        e.registerAboveAll("erros", (gui, g, partial, w, h) -> {
            if (!tremendo || System.currentTimeMillis() < sustoAte) return;
            var fonte = Minecraft.getInstance().font;
            int quantos = 2 + (int) (forca() * 16);          // cada vez mais janelas
            for (int i = 0; i < quantos; i++) {
                var r = new java.util.Random(inicioTremor + i * 7919L);
                int x = r.nextInt(Math.max(1, w - 170)), y = r.nextInt(Math.max(1, h - 62));
                g.fill(x - 1, y - 1, x + 171, y + 61, 0xFF000000);
                g.fill(x, y, x + 170, y + 60, 0xFFC0C0C0);
                g.fill(x + 2, y + 2, x + 168, y + 14, 0xFF000080);
                g.drawString(fonte, "ERRO", x + 5, y + 4, 0xFFFFFF, false);
                g.drawString(fonte, "X", x + 159, y + 4, 0xFFFFFF, false);
                g.drawString(fonte, ERROS[r.nextInt(ERROS.length)], x + 8, y + 22, 0x000000, false);
                g.fill(x + 65, y + 40, x + 105, y + 54, 0xFF808080);
                g.drawString(fonte, "OK", x + 79, y + 43, 0x000000, false);
            }
        });
        e.registerAboveAll("susto", (gui, g, partial, w, h) -> {
            if (System.currentTimeMillis() > sustoAte) return;
            int tremor = (int) (Math.random() * 12) - 6;
            g.blit(Mod_.rl("textures/susto.png"), tremor - 8, -tremor - 8, w + 16, h + 16, 0, 0, 498, 284, 498, 284);
        });
    }

    static class DesenhoCorpo extends EntityRenderer<Corpo> {
        DesenhoCorpo(EntityRendererProvider.Context ctx) { super(ctx); }

        @Override
        public void render(Corpo c, float yaw, float partial, PoseStack pose, MultiBufferSource buf, int luz) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(-c.getYRot()));
            switch (c.tipo()) {
                case Corpo.PORCO -> Malha.desenhar("porco", pose, buf, luz);
                case Corpo.VACA -> Malha.desenhar("vaca", pose, buf, luz);
                case Corpo.ESQUELETO -> Malha.desenhar("esqueleto", pose, buf, luz);
                case Corpo.CAIDO -> Malha.deitada("textures/caido.png", 2.2f, 1.017f, .08f, pose, buf, luz);
                default -> Malha.deitada("textures/sangue.png", 1.8f, 1.8f, 0f, pose, buf, luz);
            }
            pose.popPose();
        }

        @Override
        public ResourceLocation getTextureLocation(Corpo c) { return Mod_.rl("textures/sangue.png"); }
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
            if (v.modo() == Visitante.TRANSFORMADO) {
                Malha.desenhar("fase3", pose, buf, LightTexture.FULL_BRIGHT);
                pose.popPose();
                super.render(v, yaw, partial, pose, buf, luz);
                return;
            }
            if (v.modo() == Visitante.PEDINDO || v.modo() == Visitante.ESPIANDO) {   // parado
                VertexConsumer q = buf.getBuffer(RenderType.entityCutoutNoCull(Mod_.rl(
                        "textures/parado.png")));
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
                case Visitante.PERSEGUINDO, Visitante.TRANSFORMADO -> {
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
