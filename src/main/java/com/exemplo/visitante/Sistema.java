package com.exemplo.visitante;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;

import net.minecraft.client.Minecraft;

/** Microfone e papel de parede. Os dois ficam DESLIGADOS ate o jogador permitir. */
class Sistema {
    static boolean mic, parede, decidido;
    static volatile int nivel;
    static volatile long ouvirAte;
    static Thread thread;

    static Path arquivo() { return Minecraft.getInstance().gameDirectory.toPath().resolve("config/visitante.properties"); }

    static void carregar() {
        try (var in = Files.newInputStream(arquivo())) {
            var p = new Properties();
            p.load(in);
            mic = Boolean.parseBoolean(p.getProperty("mic"));
            parede = Boolean.parseBoolean(p.getProperty("parede"));
            decidido = true;
        } catch (Exception ex) {
            decidido = false;
        }
    }

    static void salvar() {
        decidido = true;
        try {
            Files.createDirectories(arquivo().getParent());
            Files.writeString(arquivo(), "mic=" + mic + "\nparede=" + parede + "\n");
        } catch (Exception ignored) {}
    }

    /** Mede so o volume; nada e gravado. Fecha sozinho quando a noite acaba. */
    static void escutar() {
        if (!mic) return;
        ouvirAte = System.currentTimeMillis() + 1500;
        if (thread != null && thread.isAlive()) return;
        thread = new Thread(() -> {
            var formato = new AudioFormat(16000, 16, 1, true, false);
            try (var linha = AudioSystem.getTargetDataLine(formato)) {
                linha.open(formato);
                linha.start();
                byte[] b = new byte[1600];
                while (System.currentTimeMillis() < ouvirAte) {
                    int n = linha.read(b, 0, b.length);
                    double soma = 0;
                    for (int i = 0; i + 1 < n; i += 2) {
                        short v = (short) ((b[i] & 255) | (b[i + 1] << 8));
                        soma += (double) v * v;
                    }
                    double rms = Math.sqrt(soma / Math.max(1, n / 2));
                    nivel = (int) Math.min(100, rms / 15);
                }
            } catch (Exception ex) {
                nivel = 0;
            }
        }, "visitante-mic");
        thread.setDaemon(true);
        thread.start();
    }

    /** Windows: troca o papel de parede e devolve o antigo depois de 30 segundos. */
    static void trocarParede() {
        if (!parede || !System.getProperty("os.name").toLowerCase().startsWith("windows")) return;
        try {
            Path img = Files.createTempFile("visitante", ".png");
            try (var in = Minecraft.getInstance().getResourceManager().open(Mod_.rl("textures/parede.png"))) {
                Files.write(img, in.readAllBytes());
            }
            String script = String.join("\n",
                    "$antigo = (Get-ItemProperty 'HKCU:\\Control Panel\\Desktop').WallPaper",
                    "$copia = Join-Path $env:TEMP 'visitante_antigo.img'",
                    "if ($antigo -and (Test-Path -LiteralPath $antigo)) { Copy-Item -LiteralPath $antigo -Destination $copia -Force; $antigo = $copia }",
                    "$api = Add-Type -Name P -Namespace V -PassThru -MemberDefinition '[DllImport(\"user32.dll\", CharSet=CharSet.Unicode)] public static extern bool SystemParametersInfo(int a, int b, string c, int d);'",
                    "$null = $api::SystemParametersInfo(20, 0, '" + img.toString().replace("'", "''") + "', 3)",
                    "Start-Sleep -Seconds 30",
                    "$null = $api::SystemParametersInfo(20, 0, $antigo, 3)",
                    "");
            var log = Minecraft.getInstance().gameDirectory.toPath().resolve("logs/visitante-papel.log").toFile();
            var proc = new ProcessBuilder("powershell", "-NoProfile", "-Command", "-")
                    .redirectErrorStream(true).redirectOutput(log).start();
            proc.getOutputStream().write(script.getBytes(StandardCharsets.UTF_8));
            proc.getOutputStream().close();
        } catch (Exception ex) {
            com.mojang.logging.LogUtils.getLogger().warn("Visitante: nao troquei o papel de parede", ex);
        }
    }
}
