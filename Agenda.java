package com.exemplo.visitante;

import java.util.ArrayList;
import java.util.List;

import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Tarefas para daqui a alguns ticks do servidor. */
public class Agenda {
    record Tarefa(long quando, Runnable acao) {}

    static final List<Tarefa> LISTA = new ArrayList<>();
    static long agora;

    static void em(int ticks, Runnable r) {
        LISTA.add(new Tarefa(agora + ticks, r));
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        agora++;
        List<Tarefa> prontas = new ArrayList<>();
        LISTA.removeIf(t -> {
            if (t.quando() <= agora) {
                prontas.add(t);
                return true;
            }
            return false;
        });
        for (Tarefa t : prontas) {
            try {
                t.acao().run();
            } catch (Exception ignorado) {
            }
        }
    }
}
