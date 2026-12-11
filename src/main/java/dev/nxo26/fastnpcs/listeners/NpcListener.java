package dev.nxo26.fastnpcs.listeners;

import dev.nxo26.fastnpcs.FastNPCS;
import dev.nxo26.fastnpcs.utils.PacketInjector;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class NpcListener implements Listener {

    private final FastNPCS plugin;

    public NpcListener(FastNPCS plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        PacketInjector.inject(player, plugin);
        plugin.npcs().showAll(player);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        PacketInjector.eject(event.getPlayer());
    }
}
