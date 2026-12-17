package com.exemplo.visitante;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/** Decoracao: corpos e manchas de sangue. */
public class Corpo extends Entity {
    public static final int PORCO = 0, VACA = 1, ESQUELETO = 2, CAIDO = 3, SANGUE = 4;
    private static final EntityDataAccessor<Integer> TIPO =
            SynchedEntityData.defineId(Corpo.class, EntityDataSerializers.INT);

    public Corpo(EntityType<? extends Corpo> t, Level l) { super(t, l); }

    static void colocar(ServerLevel l, int tipo, double x, double y, double z) {
        Corpo c = Mod_.CORPO.get().create(l);
        if (c == null) return;
        c.entityData.set(TIPO, tipo);
        // cada mancha numa altura um pouco diferente, para nao piscar
        c.moveTo(x, y + (tipo == SANGUE ? .01 + l.random.nextDouble() * .02 : 0), z, l.random.nextFloat() * 360, 0);
        l.addFreshEntity(c);
    }

    @Override public boolean isPickable() { return tipo() == CAIDO; }

    @Override
    public net.minecraft.world.InteractionResult interact(net.minecraft.world.entity.player.Player p,
            net.minecraft.world.InteractionHand mao) {
        if (tipo() != CAIDO) return net.minecraft.world.InteractionResult.PASS;
        if (!level().isClientSide && p instanceof net.minecraft.server.level.ServerPlayer sp) Final.tentar(sp);
        return net.minecraft.world.InteractionResult.sidedSuccess(level().isClientSide);
    }

    int tipo() { return entityData.get(TIPO); }

    @Override protected void defineSynchedData() { entityData.define(TIPO, 0); }
    @Override protected void readAdditionalSaveData(CompoundTag t) { entityData.set(TIPO, t.getInt("tipo")); }
    @Override protected void addAdditionalSaveData(CompoundTag t) { t.putInt("tipo", tipo()); }
    @Override public Packet<ClientGamePacketListener> getAddEntityPacket() { return new ClientboundAddEntityPacket(this); }
}
