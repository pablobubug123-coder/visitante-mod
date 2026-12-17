package com.exemplo.visitante;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(Mod_.ID)
public class Mod_ {
    public static final String ID = "visitante";

    public static ResourceLocation rl(String p) { return new ResourceLocation(ID, p); }

    static final DeferredRegister<EntityType<?>> ENTIDADES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ID);
    public static RegistryObject<EntityType<Corpo>> CORPO;
    static {
        CORPO = ENTIDADES.register("corpo", () -> EntityType.Builder.<Corpo>of(Corpo::new, MobCategory.MISC)
                .sized(1f, .3f).clientTrackingRange(6).updateInterval(40).build("corpo"));
    }
    static final DeferredRegister<SoundEvent> SONS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, ID);

    public static final RegistryObject<EntityType<Visitante>> VISITANTE = ENTIDADES.register("visitante",
            () -> EntityType.Builder.of(Visitante::new, MobCategory.MISC).sized(0.9f, 2.2f).build("visitante"));
    public static final RegistryObject<SoundEvent> OLA = som("ola");
    public static final RegistryObject<SoundEvent> RISADA = som("risada");
    public static final RegistryObject<SoundEvent> ALEGRIA = som("alegria");

    static final DeferredRegister<net.minecraft.world.item.Item> ITENS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    public static final RegistryObject<net.minecraft.world.item.Item> OVO = ITENS.register("ovo_visitante",
            () -> new net.minecraftforge.common.ForgeSpawnEggItem(VISITANTE, 0x1a1a8c, 0xb01010, new net.minecraft.world.item.Item.Properties()));

    public static final RegistryObject<SoundEvent> SIM = som("sim");
    public static final RegistryObject<SoundEvent> PANICO = som("panico");
    public static final RegistryObject<SoundEvent> MUSICA = som("musica");
    public static final RegistryObject<SoundEvent> MUSICA5 = som("musica5");
    public static final RegistryObject<SoundEvent> PASSOS = som("passos");
    public static final RegistryObject<SoundEvent> CACA = som("caca");
    public static final SimpleChannel REDE = NetworkRegistry.newSimpleChannel(rl("rede"), () -> "1", "1"::equals, "1"::equals);

    /** tremer = false: mostra o susto. tremer = true: sai da tela cheia e treme. */
    public record Susto(boolean tremer) {
        public Susto() { this(false); }
    }

    public record Fase(int fase) {}
    public record Voz(int nivel) {}

    static RegistryObject<SoundEvent> som(String n) {
        return SONS.register(n, () -> SoundEvent.createVariableRangeEvent(rl(n)));
    }

    public Mod_() {
        var bus = FMLJavaModLoadingContext.get().getModEventBus();
        ENTIDADES.register(bus);
        SONS.register(bus);
        ITENS.register(bus);
        bus.addListener((net.minecraftforge.event.BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == net.minecraft.world.item.CreativeModeTabs.SPAWN_EGGS) e.accept(OVO);
        });
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(VISITANTE.get(), Visitante.atributos().build()));
        REDE.registerMessage(0, Susto.class, (m, b) -> b.writeBoolean(m.tremer()), (FriendlyByteBuf b) -> new Susto(b.readBoolean()), (m, ctx) -> {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> {
                if (m.tremer()) Cliente.tremer();
                else Cliente.mostrarSusto();
            }));
            ctx.get().setPacketHandled(true);
        });
        // fase do dia 4: 1 mundo vermelho, 2 lembranca, 3 MORRA, 4 cacada
        REDE.registerMessage(1, Fase.class, (m, b) -> b.writeByte(m.fase()), b -> new Fase(b.readByte()), (m, ctx) -> {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> Dia4.receber(m.fase())));
            ctx.get().setPacketHandled(true);
        });
        // volume do microfone (0 a 100). So o numero vai ao servidor, nunca o audio.
        REDE.registerMessage(2, Voz.class, (m, b) -> b.writeByte(m.nivel()), b -> new Voz(b.readByte()), (m, ctx) -> {
            ctx.get().enqueueWork(() -> Depois.ouvir(ctx.get().getSender(), m.nivel()));
            ctx.get().setPacketHandled(true);
        });
        MinecraftForge.EVENT_BUS.register(Depois.class);
        MinecraftForge.EVENT_BUS.register(Agenda.class);
        MinecraftForge.EVENT_BUS.register(Jogo.class);
    }
}
