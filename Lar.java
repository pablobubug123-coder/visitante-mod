package com.exemplo.visitante;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;

/** O lar dele: construido uma vez, com 3 baus, corpos e muito sangue. */
class Lar {
    static ItemStack diario(int n, String... paginas) {
        ItemStack livro = new ItemStack(Items.WRITTEN_BOOK);
        var t = livro.getOrCreateTag();
        t.putString("title", "Diário " + n);
        t.putString("author", "???");
        t.putInt("vis_pista", n);
        var lista = new net.minecraft.nbt.ListTag();
        for (String pg : paginas) lista.add(net.minecraft.nbt.StringTag.valueOf(
                Component.Serializer.toJson(Component.literal(pg))));
        t.put("pages", lista);
        return livro;
    }

    static final ItemStack[] DIARIOS() {
        return new ItemStack[]{
                diario(1, "Dia 1.\n\nEle apareceu na minha janela e perguntou se eu queria brincar. Eu disse que sim.\n\nFoi o maior erro da minha vida. Ele não grita. Ele sorri.",
                        "Ele pede coisas: madeira, pedra, ferro.\n\nEntregue antes do relógio acabar. Quanto mais rápido o som, mais perto ele está."),
                diario(2, "Dia 3.\n\nEu tentei me esconder. Ele escuta tudo: passos, voz, o barulho dos blocos.\n\nSe você se agachar no escuro, ele demora a te achar. Mas não para sempre.",
                        "No dia 4 ele deixa de pedir. O céu fica vermelho e ele vem correndo.\n\nNão pare."),
                diario(3, "Dia 5.\n\nMeu amigo está aqui, no chão do salão. Eu não consegui salvá-lo.\n\nEle ainda está aqui, e acho que só quer descansar.",
                        "Se você achar os três diários, leve todos até ele e clique no corpo com respeito.\n\nTalvez isso o liberte. E nos liberte.")};
    }

    static void construir(ServerPlayer p, int distancia) {
        var l = p.serverLevel();
        double ang = p.getRandom().nextDouble() * Math.PI * 2;
        int cx = p.getBlockX() + (int) (Math.cos(ang) * distancia), cz = p.getBlockZ() + (int) (Math.sin(ang) * distancia);
        l.getChunk(cx >> 4, cz >> 4);
        int y = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx, cz);
        var rnd = p.getRandom();
        for (int x = -7; x <= 7; x++) {
            for (int z = -7; z <= 7; z++) {
                boolean parede = Math.abs(x) == 7 || Math.abs(z) == 7;
                l.setBlockAndUpdate(new BlockPos(cx + x, y - 1, cz + z),
                        (rnd.nextInt(5) == 0 ? Blocks.CRIMSON_NYLIUM : Blocks.BLACKSTONE).defaultBlockState());
                for (int h = 0; h <= 5; h++) {
                    var bloco = h == 5 ? Blocks.POLISHED_BLACKSTONE : !parede ? Blocks.AIR
                            : rnd.nextInt(6) == 0 ? Blocks.RED_NETHER_BRICKS : Blocks.POLISHED_BLACKSTONE_BRICKS;
                    if (z == -7 && Math.abs(x) <= 1 && h <= 2) bloco = Blocks.AIR;      // entrada
                    l.setBlockAndUpdate(new BlockPos(cx + x, y + h, cz + z), bloco.defaultBlockState());
                }
            }
        }
        for (int[] c : new int[][]{{-6, -6}, {6, -6}, {-6, 6}, {6, 6}})
            l.setBlockAndUpdate(new BlockPos(cx + c[0], y, cz + c[1]), Blocks.SOUL_LANTERN.defaultBlockState());

        ItemStack[][] loot = {
                {new ItemStack(Items.DIAMOND, 8), new ItemStack(Items.GOLDEN_APPLE, 4), new ItemStack(Items.ENDER_PEARL, 6)},
                {new ItemStack(Items.IRON_INGOT, 32), new ItemStack(Items.COOKED_BEEF, 32), new ItemStack(Items.TOTEM_OF_UNDYING)},
                {new ItemStack(Items.DIAMOND_SWORD), new ItemStack(Items.DIAMOND_CHESTPLATE), new ItemStack(Items.ENCHANTED_GOLDEN_APPLE)}};
        int[][] baus = {{-4, 6}, {0, 6}, {4, 6}};
        ItemStack[] diarios = DIARIOS();
        for (int i = 0; i < 3; i++) {
            var pos = new BlockPos(cx + baus[i][0], y, cz + baus[i][1]);
            l.setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState());
            if (l.getBlockEntity(pos) instanceof ChestBlockEntity bau)
            {
                for (int k = 0; k < loot[i].length; k++) bau.setItem(11 + k * 2, loot[i][k]);
                bau.setItem(4, diarios[i]);
            }
        }

        Corpo.colocar(l, Corpo.CAIDO, cx + .5, y, cz + .5);
        for (int i = 0; i < 25; i++)                 // muito sangue em volta do corpo
            Corpo.colocar(l, Corpo.SANGUE, cx + .5 + rnd.nextGaussian() * 1.3, y, cz + .5 + rnd.nextGaussian() * 1.3);
        for (int i = 0; i < 20; i++)
            Corpo.colocar(l, Corpo.SANGUE, cx + rnd.nextInt(12) - 5.5, y, cz + rnd.nextInt(12) - 5.5);
        int[][] onde = {{-5, -3}, {5, -2}, {-4, 3}, {5, 3}};
        for (int i = 0; i < onde.length; i++)
            Corpo.colocar(l, i % 3, cx + onde[i][0] + .5, y, cz + onde[i][1] + .5);

        var d = Jogo.dados(p);
        d.putInt("larX", cx);
        d.putInt("larZ", cz);
        p.sendSystemMessage(Component.literal("§4Venha à minha casa... X " + cx + "  Y " + y + "  Z " + cz));
    }
}
