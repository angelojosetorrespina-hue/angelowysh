package com.tejedor;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

public class TejedorMod implements ModInitializer {
    public static final Item GUANTES = new Item(new Item.Settings().maxCount(1));

    public static boolean tieneGuantes(PlayerEntity p) {
        return p.getMainHandStack().isOf(GUANTES) || p.getOffHandStack().isOf(GUANTES);
    }

    @Override
    public void onInitialize() {
        Registry.register(Registries.ITEM, Identifier.of("tejedor", "guantes_red"), GUANTES);
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(e -> e.add(GUANTES));
        // Sin daño de caída mientras lleves los guantes
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
                if (tieneGuantes(p)) p.fallDistance = 0;
            }
        });
    }
}
