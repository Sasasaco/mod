package dev.sasako.modhelper;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import java.util.UUID;

/**
 * Настоящее перекладывание, только в одиночной игре: предмет переносит сам встроенный сервер.
 * На чужих серверах это были бы автоклики, за них банят, поэтому там чибики только изображают.
 */
final class RealMove {
    static boolean allowed(Config config, Slot slot) {
        Minecraft client = Minecraft.getInstance();
        return config.realMove && client.hasSingleplayerServer() && client.player != null
                && slot.container == client.player.getInventory()
                && slot.getContainerSlot() >= 9 && slot.getContainerSlot() < 36;
    }

    static void move(Slot from, Slot to) {
        Minecraft client = Minecraft.getInstance();
        var server = client.getSingleplayerServer();
        if (server == null) return;
        UUID id = client.player.getUUID();
        int a = from.getContainerSlot(), b = to.getContainerSlot();
        server.execute(() -> {
            var player = server.getPlayerList().getPlayer(id);
            if (player == null) return;
            Inventory inventory = player.getInventory();
            if (inventory.getItem(a).isEmpty() || !inventory.getItem(b).isEmpty()) return;
            inventory.setItem(b, inventory.removeItemNoUpdate(a));
            inventory.setChanged();
        });
    }
}
