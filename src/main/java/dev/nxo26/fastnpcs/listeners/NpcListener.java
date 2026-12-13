package dev.nxo26.fastnpcs.listeners;

import dev.nxo26.fastnpcs.FastNPCS;
import dev.nxo26.fastnpcs.utils.PacketInjector;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;

public final class NpcListener implements Listener {

    private static final long JOIN_FALLBACK_DELAY = 40L;
    private static final long JOIN_REMOVE_DELAY = 10L;

    private final FastNPCS plugin;

    public NpcListener(FastNPCS plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        PacketInjector.inject(player, plugin);
        plugin.npcs().markPending(player);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (plugin.npcs().completePending(player) && player.isOnline()) {
                plugin.npcs().showAll(player, JOIN_REMOVE_DELAY);
            }
        }, JOIN_FALLBACK_DELAY);
    }

    @EventHandler
    public void onMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        if (plugin.npcs().completePending(player)) {
            plugin.npcs().showAll(player, JOIN_REMOVE_DELAY);
        }
    }

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent event) {
        Player player = event.getPlayer();
        if (plugin.npcs().isPending(player)) {
            return;
        }
        plugin.npcs().handleWorldChange(player);
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) {
                plugin.npcs().handleRespawn(player);
            }
        }, 5L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.npcs().forget(event.getPlayer());
        PacketInjector.eject(event.getPlayer());
    }
}
