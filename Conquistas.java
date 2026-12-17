package com.exemplo.visitante;

import net.minecraft.server.level.ServerPlayer;

class Conquistas {
    static void dar(ServerPlayer p, String id) {
        var adv = p.server.getAdvancements().getAdvancement(Mod_.rl(id));
        if (adv == null) return;
        if (!p.getAdvancements().getOrStartProgress(adv).isDone()) p.getAdvancements().award(adv, "x");
    }
}
