package com.exemplo.visitante;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

public class Visitante extends PathfinderMob {
    public Visitante(EntityType<? extends PathfinderMob> t, Level l) {
        super(t, l);
        setNoGravity(true);
        noPhysics = true;
        noCulling = true;
    }

    public static AttributeSupplier.Builder atributos() {
        return createMobAttributes().add(Attributes.MAX_HEALTH, 20);
    }

    private boolean doOvo;

    // modo usado pela animação
    public static final byte PEDINDO = 0, PERSEGUINDO = 1, ESPIANDO = 2, FELIZ = 3, TRANSFORMADO = 4, TRANSFORMANDO = 5;
    int mudouEm;                                 // quando o modo mudou (para animar)
    private static final net.minecraft.network.syncher.EntityDataAccessor<Byte> MODO =
            net.minecraft.network.syncher.SynchedEntityData.defineId(Visitante.class,
                    net.minecraft.network.syncher.EntityDataSerializers.BYTE);

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(MODO, PEDINDO);
    }

    @Override
    public void onSyncedDataUpdated(net.minecraft.network.syncher.EntityDataAccessor<?> chave) {
        super.onSyncedDataUpdated(chave);
        if (MODO.equals(chave)) mudouEm = tickCount;
    }

    public byte modo() { return entityData.get(MODO); }
    public void modo(byte m) { entityData.set(MODO, m); }

    @Override
    public net.minecraft.world.entity.SpawnGroupData finalizeSpawn(net.minecraft.world.level.ServerLevelAccessor l,
            net.minecraft.world.DifficultyInstance dif, net.minecraft.world.entity.MobSpawnType tipo,
            net.minecraft.world.entity.SpawnGroupData g, net.minecraft.nbt.CompoundTag tag) {
        doOvo = tipo == net.minecraft.world.entity.MobSpawnType.SPAWN_EGG;
        return super.finalizeSpawn(l, dif, tipo, g, tag);
    }

    @Override
    public void tick() {
        super.tick();
        if (doOvo && !level().isClientSide) {       // ovo: começa o próximo pedido
            doOvo = false;
            if (level().getNearestPlayer(this, 16) instanceof ServerPlayer sp) Jogo.chamar(sp);
            discard();
        }
    }

    @Override public boolean isInvulnerableTo(DamageSource s) { return true; }
    @Override public boolean shouldBeSaved() { return false; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean removeWhenFarAway(double d) { return false; }

    @Override
    public InteractionResult mobInteract(Player p, InteractionHand h) {
        if (p instanceof ServerPlayer sp && h == InteractionHand.MAIN_HAND) Jogo.entregar(sp, this);
        return InteractionResult.sidedSuccess(level().isClientSide);
    }
}
